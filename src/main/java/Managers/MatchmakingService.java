package Managers;

import models.WaitingPlayer;
import games.GameSession;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.Message;
import gamebot.GameBot;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class MatchmakingService {
    private ConcurrentLinkedQueue<WaitingPlayer> waitingQueue = new ConcurrentLinkedQueue<>();
    private GameManager gameManager;
    private UserManager userManager;
    private ScheduledExecutorService matchmaker = Executors.newScheduledThreadPool(1);
    private GameBot bot;
    private ConcurrentHashMap<Long, Long> playerJoinTime = new ConcurrentHashMap<>();
    private ConcurrentHashMap<Long, Boolean> playerSearching = new ConcurrentHashMap<>();
    private ConcurrentHashMap<Long, Integer> playerLastMessageId = new ConcurrentHashMap<>();
    private ConcurrentHashMap<Long, Thread> playerTimerThreads = new ConcurrentHashMap<>();

    public MatchmakingService(GameManager gameManager, UserManager userManager, GameBot bot) {
        this.gameManager = gameManager;
        this.userManager = userManager;
        this.bot = bot;
        this.matchmaker.scheduleAtFixedRate(this::tryMatchPlayers, 1, 1, TimeUnit.SECONDS);
    }

    public void addPlayerToQueue(Long userId, Long chatId) {
        waitingQueue.add(new WaitingPlayer(userId, chatId));
        playerJoinTime.put(userId, System.currentTimeMillis());
        playerSearching.put(userId, true);

        // СРАЗУ проверяем есть ли соперник
        if (tryInstantMatch(userId, chatId)) {
            return; // Если нашли мгновенно - выходим
        }

        // Если нет - запускаем таймер
        startQueueUpdateTimer(userId, chatId);
    }

    private boolean tryInstantMatch(Long userId, Long chatId) {
        // Ищем другого игрока в очереди (не себя)
        WaitingPlayer otherPlayer = waitingQueue.stream()
                .filter(player -> !player.getUserId().equals(userId))
                .findFirst()
                .orElse(null);

        if (otherPlayer != null) {
            // Нашли соперника! Удаляем обоих из очереди
            waitingQueue.removeIf(player -> player.getUserId().equals(userId) ||
                    player.getUserId().equals(otherPlayer.getUserId()));

            // Останавливаем поиск для обоих
            playerSearching.remove(userId);
            playerSearching.remove(otherPlayer.getUserId());

            // Сохраняем время
            Long userJoinTime = playerJoinTime.get(userId);
            Long otherJoinTime = playerJoinTime.get(otherPlayer.getUserId());

            // Очищаем данные
            playerJoinTime.remove(userId);
            playerJoinTime.remove(otherPlayer.getUserId());
            playerLastMessageId.remove(userId);
            playerLastMessageId.remove(otherPlayer.getUserId());

            // Останавливаем таймеры если они запущены
            stopPlayerTimer(userId);
            stopPlayerTimer(otherPlayer.getUserId());

            // Создаем игру
            GameSession game = gameManager.createGame(
                    userId, otherPlayer.getUserId(),
                    chatId, otherPlayer.getChatId(), false
            );

            // Уведомляем игроков
            notifyGameStart(
                    new WaitingPlayer(userId, chatId),
                    otherPlayer,
                    game, false,
                    userJoinTime, otherJoinTime
            );

            System.out.println("⚡ INSTANT MATCH: " + userId + " vs " + otherPlayer.getUserId());
            return true;
        }

        return false;
    }

    public void removePlayerFromQueue(Long userId) {
        waitingQueue.removeIf(player -> player.getUserId().equals(userId));
        playerJoinTime.remove(userId);
        playerSearching.remove(userId);
        playerLastMessageId.remove(userId);
        stopPlayerTimer(userId);
    }

    private void stopPlayerTimer(Long userId) {
        Thread timerThread = playerTimerThreads.get(userId);
        if (timerThread != null && timerThread.isAlive()) {
            timerThread.interrupt();
        }
        playerTimerThreads.remove(userId);
    }

    public boolean isPlayerSearching(Long userId) {
        return playerSearching.containsKey(userId);
    }

    private void startQueueUpdateTimer(Long userId, Long chatId) {
        Thread timerThread = new Thread(() -> {
            try {
                long startTime = System.currentTimeMillis();

                // Сначала отправляем начальное сообщение
                int initialMessageId = sendInitialQueueMessage(userId, chatId);
                if (initialMessageId != -1) {
                    playerLastMessageId.put(userId, initialMessageId);
                }

                for (int seconds = 1; seconds <= 10; seconds++) {
                    if (!playerSearching.containsKey(userId) || Thread.currentThread().isInterrupted()) {
                        return; // Игрок вышел из очереди или нашел соперника
                    }

                    Thread.sleep(1000);

                    long elapsed = (System.currentTimeMillis() - startTime) / 1000;
                    long remaining = 10 - elapsed;

                    if (remaining > 0 && playerSearching.containsKey(userId)) {
                        updateQueueStatus(userId, chatId, elapsed, remaining);
                    }
                }

                // После 10 секунд принудительно запускаем игру с AI
                if (playerSearching.containsKey(userId)) {
                    startAIGame(userId, chatId);
                }

            } catch (InterruptedException e) {
                System.out.println("⏹️ Timer stopped for user: " + userId);
                // Нормальное завершение при прерывании
            } catch (Exception e) {
                System.err.println("❌ Error in queue timer: " + e.getMessage());
            }
        });

        timerThread.start();
        playerTimerThreads.put(userId, timerThread);
    }

    private int sendInitialQueueMessage(Long userId, Long chatId) {
        try {
            SendMessage message = new SendMessage();
            message.setChatId(chatId.toString());
            message.setText("🔍 Ищем соперника...\n\n" +
                    "👤 Ты в очереди\n" +
                    "⏰ Максимальное время: 10 сек\n\n" +
                    "Если найдутся 2 игрока - будет PvP\n" +
                    "Если никого - игра с AI 🤖");

            InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
            List<List<InlineKeyboardButton>> rows = new ArrayList<>();

            List<InlineKeyboardButton> row1 = new ArrayList<>();
            InlineKeyboardButton cancelBtn = new InlineKeyboardButton();
            cancelBtn.setText("❌ Отменить поиск");
            cancelBtn.setCallbackData("menu_cancel_search");
            row1.add(cancelBtn);

            rows.add(row1);
            keyboard.setKeyboard(rows);
            message.setReplyMarkup(keyboard);

            Message sentMessage = bot.executeMessageWithReturn(message);
            return sentMessage.getMessageId();

        } catch (Exception e) {
            System.err.println("❌ Error sending initial queue message: " + e.getMessage());
            return -1;
        }
    }

    private void updateQueueStatus(Long userId, Long chatId, long elapsed, long remaining) {
        int queueSize = getQueueSize();
        String queueText = getQueueText(queueSize);

        String messageText = String.format(
                "🔍 Ищем соперника...\n\n" +
                        "%s\n" +
                        "⏰ Прошло: %d сек\n" +
                        "🕐 Осталось: %d сек\n\n" +
                        "Если найдутся 2 игрока - будет PvP\n" +
                        "Если никого - игра с AI 🤖",
                queueText, elapsed, remaining
        );

        Integer lastMessageId = playerLastMessageId.get(userId);
        if (lastMessageId != null) {
            try {
                EditMessageText message = new EditMessageText();
                message.setChatId(chatId.toString());
                message.setMessageId(lastMessageId);
                message.setText(messageText);

                InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
                List<List<InlineKeyboardButton>> rows = new ArrayList<>();

                List<InlineKeyboardButton> row1 = new ArrayList<>();
                InlineKeyboardButton cancelBtn = new InlineKeyboardButton();
                cancelBtn.setText("❌ Отменить поиск");
                cancelBtn.setCallbackData("menu_cancel_search");
                row1.add(cancelBtn);

                rows.add(row1);
                keyboard.setKeyboard(rows);
                message.setReplyMarkup(keyboard);

                bot.executeEditMessage(message);

            } catch (Exception e) {
                System.err.println("❌ Error updating queue status: " + e.getMessage());
            }
        }
    }

    private void startAIGame(Long userId, Long chatId) {
        if (!playerSearching.containsKey(userId)) {
            return;
        }

        removePlayerFromQueue(userId);

        Long aiPlayerId = -1L;
        GameSession game = gameManager.createGame(userId, aiPlayerId, chatId, chatId, true);

        // Пытаемся отправить сообщение с повторными попытками
        boolean messageSent = false;
        int attempts = 0;

        while (!messageSent && attempts < 3) {
            try {
                attempts++;
                SendMessage message = new SendMessage();
                message.setChatId(chatId.toString());
                message.setText("⏰ Время поиска истекло! Запускаем игру с AI 🤖\n\n" + game.getBoardState());
                message.setReplyMarkup(game.getKeyboard());

                bot.executeMessage(message);
                messageSent = true;
                System.out.println("🤖 AI game started for user: " + userId);

            } catch (Exception e) {
                System.err.println("❌ Attempt " + attempts + " failed for AI game: " + e.getMessage());

                if (attempts < 3) {
                    try {
                        Thread.sleep(2000); // Ждем 2 секунды перед повторной попыткой
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }

        if (!messageSent) {
            System.err.println("❌ Failed to start AI game after 3 attempts for user: " + userId);
        }
    }

    private void tryMatchPlayers() {
        // Этот метод теперь резервный - основная логика в tryInstantMatch
        if (waitingQueue.size() >= 2) {
            WaitingPlayer player1 = waitingQueue.poll();
            WaitingPlayer player2 = waitingQueue.poll();

            if (player1 != null && player2 != null) {
                playerSearching.remove(player1.getUserId());
                playerSearching.remove(player2.getUserId());

                Long player1JoinTime = playerJoinTime.get(player1.getUserId());
                Long player2JoinTime = playerJoinTime.get(player2.getUserId());

                playerJoinTime.remove(player1.getUserId());
                playerJoinTime.remove(player2.getUserId());
                playerLastMessageId.remove(player1.getUserId());
                playerLastMessageId.remove(player2.getUserId());
                stopPlayerTimer(player1.getUserId());
                stopPlayerTimer(player2.getUserId());

                GameSession game = gameManager.createGame(
                        player1.getUserId(), player2.getUserId(),
                        player1.getChatId(), player2.getChatId(), false
                );

                notifyGameStart(player1, player2, game, false, player1JoinTime, player2JoinTime);

                System.out.println("🔄 BACKUP MATCH: " + player1.getUserId() + " vs " + player2.getUserId());
            }
        }
    }

    private String getQueueText(int queueSize) {
        if (queueSize == 0) {
            return "👤 Ты первый в очереди";
        } else if (queueSize == 1) {
            return "👥 Игроков в очереди: 2 (ты + 1 другой)";
        } else {
            return "👥 Игроков в очереди: " + (queueSize + 1);
        }
    }

    private void notifyGameStart(WaitingPlayer player1, WaitingPlayer player2, GameSession game, boolean vsAI, Long player1JoinTime, Long player2JoinTime) {
        try {
            if (!vsAI) {
                long searchTime1 = (System.currentTimeMillis() - player1JoinTime) / 1000;
                String messageText1 = "🎮 Найден противник! 🎯\n\n" +
                        "⏱️ Поиск занял: " + searchTime1 + " сек\n\n" +
                        game.getBoardState();

                Integer lastMessageId1 = playerLastMessageId.get(player1.getUserId());
                if (lastMessageId1 != null) {
                    try {
                        EditMessageText message1 = new EditMessageText();
                        message1.setChatId(player1.getChatId().toString());
                        message1.setMessageId(lastMessageId1);
                        message1.setText(messageText1);
                        message1.setReplyMarkup(game.getKeyboard());
                        bot.executeEditMessage(message1);
                    } catch (Exception e) {
                        SendMessage newMessage1 = new SendMessage();
                        newMessage1.setChatId(player1.getChatId().toString());
                        newMessage1.setText(messageText1);
                        newMessage1.setReplyMarkup(game.getKeyboard());
                        bot.executeMessage(newMessage1);
                    }
                } else {
                    SendMessage message1 = new SendMessage();
                    message1.setChatId(player1.getChatId().toString());
                    message1.setText(messageText1);
                    message1.setReplyMarkup(game.getKeyboard());
                    bot.executeMessage(message1);
                }

                if (player2 != null) {
                    long searchTime2 = (System.currentTimeMillis() - player2JoinTime) / 1000;
                    String messageText2 = "🎮 Найден противник! 🎯\n\n" +
                            "⏱️ Поиск занял: " + searchTime2 + " сек\n\n" +
                            game.getBoardState();

                    Integer lastMessageId2 = playerLastMessageId.get(player2.getUserId());
                    if (lastMessageId2 != null) {
                        try {
                            EditMessageText message2 = new EditMessageText();
                            message2.setChatId(player2.getChatId().toString());
                            message2.setMessageId(lastMessageId2);
                            message2.setText(messageText2);
                            message2.setReplyMarkup(game.getKeyboard());
                            bot.executeEditMessage(message2);
                        } catch (Exception e) {
                            SendMessage newMessage2 = new SendMessage();
                            newMessage2.setChatId(player2.getChatId().toString());
                            newMessage2.setText(messageText2);
                            newMessage2.setReplyMarkup(game.getKeyboard());
                            bot.executeMessage(newMessage2);
                        }
                    } else {
                        SendMessage message2 = new SendMessage();
                        message2.setChatId(player2.getChatId().toString());
                        message2.setText(messageText2);
                        message2.setReplyMarkup(game.getKeyboard());
                        bot.executeMessage(message2);
                    }
                }
            }

            System.out.println("✅ Game started: " + player1.getUserId() + " vs " +
                    (vsAI ? "AI" : player2.getUserId()));

        } catch (Exception e) {
            System.err.println("❌ Error notifying game start: " + e.getMessage());
        }
    }

    public int getQueueSize() {
        return waitingQueue.size();
    }
}