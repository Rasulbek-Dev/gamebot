package gamebot;

import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.bots.DefaultBotOptions;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import Managers.*;
import games.GameSession;
import models.User;

import java.util.*;

public class GameBot extends TelegramLongPollingBot {

    private final GameManager gameManager;
    private final UserManager userManager;
    private final MatchmakingService matchmaking;
    private final FileStorageManager storage;

    // Конструктор с кастомными опциями
    public GameBot(String botToken, FileStorageManager storage, DefaultBotOptions options) {
        super(options, botToken);
        this.storage = storage;
        this.userManager = new UserManager(storage);
        this.gameManager = new GameManager();
        this.matchmaking = new MatchmakingService(gameManager, userManager, this);

        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown));
    }

    // Старый конструктор для обратной совместимости
    public GameBot(String botToken, FileStorageManager storage) {
        super(botToken);
        this.storage = storage;
        this.userManager = new UserManager(storage);
        this.gameManager = new GameManager();
        this.matchmaking = new MatchmakingService(gameManager, userManager, this);

        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown));
    }

    public void executeMessage(SendMessage message) {
        executeMessageWithRetry(message, 3);
    }

    private void executeMessageWithRetry(SendMessage message, int maxAttempts) {
        int attempts = 0;
        while (attempts < maxAttempts) {
            try {
                attempts++;
                execute(message);
                return; // Успешно отправлено
            } catch (TelegramApiException e) {
                System.err.println("❌ SendMessage attempt " + attempts + " failed: " + e.getMessage());

                if (attempts < maxAttempts) {
                    try {
                        Thread.sleep(2000); // Ждем 2 секунды
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                } else {
                    System.err.println("💥 Failed to send message after " + maxAttempts + " attempts");
                }
            }
        }
    }

    public org.telegram.telegrambots.meta.api.objects.Message executeMessageWithReturn(SendMessage message) throws TelegramApiException {
        return execute(message);
    }

    public void executeEditMessage(EditMessageText message) {
        int attempts = 0;
        while (attempts < 3) {
            try {
                attempts++;
                execute(message);
                return;
            } catch (TelegramApiException e) {
                if (e.getMessage() != null && e.getMessage().contains("message is not modified")) {
                    System.out.println("ℹ️ Message not modified (no changes)");
                    return;
                }

                System.err.println("❌ EditMessage attempt " + attempts + " failed: " + e.getMessage());

                if (attempts < 3) {
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                } else {
                    System.err.println("💥 Failed to edit message after " + attempts + " attempts");
                }
            }
        }
    }

    private void shutdown() {
        System.out.println("💾 Сохраняем данные перед выходом...");
        storage.saveUsers(userManager.getUsersMap());
        System.out.println("✅ Данные сохранены. Выход.");
    }

    @Override
    public void onUpdateReceived(Update update) {
        try {
            if (update.hasMessage() && update.getMessage().hasText()) {
                handleMessage(update.getMessage());
            } else if (update.hasCallbackQuery()) {
                handleCallbackQuery(update.getCallbackQuery());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void handleMessage(org.telegram.telegrambots.meta.api.objects.Message message) {
        Long chatId = message.getChatId();
        String text = message.getText();
        Long userId = message.getFrom().getId();
        String username = message.getFrom().getUserName();

        userManager.createUserIfNotExists(userId, username);

        switch (text) {
            case "/start":
                sendWelcomeMessage(chatId, userId);
                break;
            case "🎮 Найти игру":
                handleFindGame(chatId, userId);
                break;
            case "📊 Статистика":
                sendStatistics(chatId, userId);
                break;
            case "⭐ Премиум":
                sendPremiumInfo(chatId, userId);
                break;
            case "ℹ️ Помощь":
                sendHelp(chatId);
                break;
            default:
                sendUnknownCommand(chatId);
        }
    }

    private void sendWelcomeMessage(Long chatId, Long userId) {
        String welcomeText = "🎮 Добро пожаловать в Game Bot!\n\n" +
                "Здесь ты можешь:\n" +
                "• 🎮 Играть в крестики-нолики\n" +
                "• 🤖 Сражаться с умным AI\n" +
                "• 👥 Играть с реальными соперниками\n" +
                "• ⭐ Зарабатывать звезды и покупать премиум\n\n" +
                "📞 По всем вопросам обращаться:\n" +
                "@r_rrup\n" +
                "@YulyaRit\n\n" +
                "Выберите действие из меню:";

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(welcomeText);

        InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        List<InlineKeyboardButton> row = new ArrayList<>();
        InlineKeyboardButton menuBtn = new InlineKeyboardButton();
        menuBtn.setText("📋 Открыть меню");
        menuBtn.setCallbackData("menu_main");
        row.add(menuBtn);

        rows.add(row);
        keyboard.setKeyboard(rows);
        message.setReplyMarkup(keyboard);

        executeMessage(message);
    }

    private void handleCallbackQuery(org.telegram.telegrambots.meta.api.objects.CallbackQuery callbackQuery) {
        String data = callbackQuery.getData();
        Long chatId = callbackQuery.getMessage().getChatId();
        Long userId = callbackQuery.getFrom().getId();
        Integer messageId = callbackQuery.getMessage().getMessageId();

        System.out.println("📨 Callback received: " + data + " from user: " + userId + " in chat: " + chatId);

        try {
            if (data.startsWith("game_")) {
                handleGameAction(data, chatId, userId, messageId);
            } else if (data.startsWith("menu_")) {
                handleMenuAction(data, chatId, userId, messageId);
            } else if (data.startsWith("premium_")) {
                handlePremiumAction(data, chatId, userId);
            } else if (data.equals("game_empty")) {
                // Игнорируем нажатия на занятые клетки
                System.out.println("ℹ️ Ignored click on occupied cell");
            } else {
                System.out.println("❌ Unknown callback: " + data);
            }
        } catch (Exception e) {
            System.err.println("💥 Unhandled exception in callback: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleGameAction(String data, Long chatId, Long userId, Integer messageId) {
        System.out.println("=== GAME ACTION START ===");
        System.out.println("📨 Data: " + data);
        System.out.println("👤 User: " + userId);
        System.out.println("💬 Chat: " + chatId);
        System.out.println("📝 Message ID: " + messageId);

        try {
            System.out.println("🎮 Handling game action: " + data);

            // Упрощенный парсинг gameId
            String[] parts = data.split("_");
            if (parts.length < 4) {
                System.out.println("❌ Invalid game action format: " + data);
                return;
            }

            // Формат: game_TIMESTAMP_PLAYER1_PLAYER2_move_X,Y
            String gameId = parts[0] + "_" + parts[1] + "_" + parts[2] + "_" + parts[3];
            String action = parts.length > 4 ? parts[4] : "";
            String param = parts.length > 5 ? parts[5] : "";

            System.out.println("🔍 Looking for game: " + gameId);
            System.out.println("📝 Action: " + action + ", Param: " + param);

            GameSession game = gameManager.getGame(gameId);
            if (game == null) {
                System.out.println("❌ Game not found: " + gameId);
                SendMessage errorMsg = new SendMessage();
                errorMsg.setChatId(chatId.toString());
                errorMsg.setText("❌ Игра не найдена или завершена. Начните новую игру.");
                executeMessage(errorMsg);
                return;
            }

            if (!game.isPlayerInGame(userId)) {
                System.out.println("❌ User " + userId + " not in game " + gameId);
                return;
            }

            System.out.println("✅ Processing move for user: " + userId + " in game: " + gameId);
            System.out.println("🎯 Player1: " + game.getPlayer1() + ", Player2: " + game.getPlayer2());
            System.out.println("🔄 Player1 turn: " + game.isPlayer1Turn());

            // Сохраняем состояние до хода
            boolean wasPlayer1Turn = game.isPlayer1Turn();

            // Обрабатываем ход
            game.handleAction(userId, action, param);

            // 🔥 ОСНОВНОЕ ИСПРАВЛЕНИЕ: ОБНОВЛЯЕМ ДОСКУ У ВСЕХ ИГРОКОВ СРАЗУ
            updateGameBoardForAllPlayers(game, messageId);

            // Если игра с AI и ход перешел к AI
            if (game.isVsAI() && !game.isGameOver() && wasPlayer1Turn && !game.isPlayer1Turn()) {
                System.out.println("🤖 AI making move...");

                // Делаем ход AI
                game.makeAIMove();

                // 🔥 СРАЗУ обновляем доску после хода AI
                updateGameBoardForAllPlayers(game, messageId);
            }

            // Проверяем окончание игры
            if (game.isGameOver() && game.getWinner() != null) {
                handleGameEnd(game, userId, chatId);
            }

        } catch (Exception e) {
            System.err.println("💥 Error in handleGameAction: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // 🔥 НОВЫЙ МЕТОД: обновляет доску у всех игроков
    private void updateGameBoardForAllPlayers(GameSession game, Integer currentMessageId) {
        try {
            System.out.println("🔄 Updating board for all players in game: " + game.getGameId());

            // Обновляем у первого игрока
            if (game.getChatId1() != null) {
                updateGameBoardForPlayer(game, game.getChatId1(), currentMessageId);
            }

            // Обновляем у второго игрока (если не AI)
            if (!game.isVsAI() && game.getChatId2() != null && !game.getChatId2().equals(game.getChatId1())) {
                updateGameBoardForPlayer(game, game.getChatId2(), null); // Для противника всегда новое сообщение
            }

            System.out.println("✅ Boards updated for all players");

        } catch (Exception e) {
            System.err.println("❌ Error updating boards for all players: " + e.getMessage());
        }
    }

    // 🔥 НОВЫЙ МЕТОД: обновляет доску для конкретного игрока
    private void updateGameBoardForPlayer(GameSession game, Long chatId, Integer messageId) {
        try {
            if (messageId != null) {
                // Пытаемся отредактировать существующее сообщение
                EditMessageText editMessage = new EditMessageText();
                editMessage.setChatId(chatId.toString());
                editMessage.setMessageId(messageId);
                editMessage.setText(game.getBoardState());
                editMessage.setReplyMarkup(game.getKeyboard());

                executeEditMessage(editMessage);
                System.out.println("✅ Board edited for player: " + chatId);
            } else {
                // Отправляем новое сообщение
                SendMessage newMessage = new SendMessage();
                newMessage.setChatId(chatId.toString());
                newMessage.setText(game.getBoardState());
                newMessage.setReplyMarkup(game.getKeyboard());
                executeMessage(newMessage);
                System.out.println("✅ New board sent for player: " + chatId);
            }
        } catch (Exception e) {
            System.err.println("❌ Error updating board for player " + chatId + ": " + e.getMessage());

            // Fallback: всегда отправляем новое сообщение при ошибке
            try {
                SendMessage newMessage = new SendMessage();
                newMessage.setChatId(chatId.toString());
                newMessage.setText(game.getBoardState());
                newMessage.setReplyMarkup(game.getKeyboard());
                executeMessage(newMessage);
                System.out.println("✅ Fallback board sent for player: " + chatId);
            } catch (Exception ex) {
                System.err.println("💥 Critical error sending board to player " + chatId + ": " + ex.getMessage());
            }
        }
    }

    // 🔥 НОВЫЙ МЕТОД: обработка окончания игры
    private void handleGameEnd(GameSession game, Long userId, Long chatId) {
        boolean userWon = game.getWinner().equals(userId);
        userManager.updateUserStats(userId, userWon);
        System.out.println("🏆 Game over! Winner: " + game.getWinner() + " User won: " + userWon);

        // Уведомляем всех игроков о результате
        notifyAllPlayersGameResult(game, userWon, userId);

        // Завершаем игру
        gameManager.endGame(game.getGameId());
    }

    // 🔥 НОВЫЙ МЕТОД: уведомление всех игроков о результате
    private void notifyAllPlayersGameResult(GameSession game, boolean userWon, Long userId) {
        try {
            String resultText;
            if (game.isVsAI()) {
                if (userWon) {
                    User user = userManager.getUser(userId);
                    resultText = "🎉 Поздравляем! Вы победили AI! +1 ⭐\n\n" +
                            "Теперь у вас: " + user.getStars() + " ⭐\n\n" +
                            "Возвращаем в главное меню...";
                } else {
                    resultText = "😞 AI победил! Не расстраивайтесь, попробуйте еще раз!\n\n" +
                            "Возвращаем в главное меню...";
                }
            } else {
                if (userWon) {
                    User user = userManager.getUser(userId);
                    resultText = "🎉 Поздравляем! Вы победили! +1 ⭐\n\n" +
                            "Теперь у вас: " + user.getStars() + " ⭐\n\n" +
                            "Возвращаем в главное меню...";
                } else {
                    resultText = "😞 Вы проиграли. Не расстраивайтесь, попробуйте еще раз!\n\n" +
                            "Возвращаем в главное меню...";
                }
            }

            // Отправляем результат первому игроку
            SendMessage resultMsg1 = new SendMessage();
            resultMsg1.setChatId(game.getChatId1().toString());
            resultMsg1.setText(resultText);
            executeMessage(resultMsg1);

            // Отправляем результат второму игроку (если не AI)
            if (!game.isVsAI() && game.getChatId2() != null) {
                String resultText2;
                boolean secondPlayerWon = game.getWinner().equals(game.getPlayer2());

                if (secondPlayerWon) {
                    User user2 = userManager.getUser(game.getPlayer2());
                    resultText2 = "🎉 Поздравляем! Вы победили! +1 ⭐\n\n" +
                            "Теперь у вас: " + user2.getStars() + " ⭐\n\n" +
                            "Возвращаем в главное меню...";
                } else {
                    resultText2 = "😞 Вы проиграли. Не расстраивайтесь, попробуйте еще раз!\n\n" +
                            "Возвращаем в главное меню...";
                }

                SendMessage resultMsg2 = new SendMessage();
                resultMsg2.setChatId(game.getChatId2().toString());
                resultMsg2.setText(resultText2);
                executeMessage(resultMsg2);
            }

            // Задержка перед показом меню
            new Thread(() -> {
                try {
                    Thread.sleep(2000);
                    // Показываем меню всем игрокам
                    sendMainMenu(game.getChatId1(), game.getPlayer1());
                    if (!game.isVsAI() && game.getChatId2() != null) {
                        sendMainMenu(game.getChatId2(), game.getPlayer2());
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }).start();

        } catch (Exception e) {
            System.err.println("❌ Error notifying players of game result: " + e.getMessage());
        }
    }

    private void handleMenuAction(String data, Long chatId, Long userId, Integer messageId) {
        System.out.println("📋 Handling menu action: " + data);

        switch (data) {
            case "menu_main":
                sendMainMenu(chatId, userId);
                break;
            case "menu_find_game":
                handleFindGame(chatId, userId);
                break;
            case "menu_stats":
                sendStatistics(chatId, userId);
                break;
            case "menu_premium":
                sendPremiumInfo(chatId, userId);
                break;
            case "menu_cancel_search":
                // Проверяем, ищет ли еще игрок
                if (matchmaking.isPlayerSearching(userId)) {
                    matchmaking.removePlayerFromQueue(userId);
                    SendMessage cancelMsg = new SendMessage();
                    cancelMsg.setChatId(chatId.toString());
                    cancelMsg.setText("❌ Поиск отменен.");
                    executeMessage(cancelMsg);
                }
                sendMainMenu(chatId, userId);
                break;
            case "menu_help":
                sendHelp(chatId);
                break;
        }
    }

    private void handlePremiumAction(String data, Long chatId, Long userId) {
        if (data.equals("premium_buy")) {
            boolean success = userManager.buyPremium(userId);
            SendMessage message = new SendMessage();
            message.setChatId(chatId.toString());

            if (success) {
                message.setText("🎉 Поздравляем! Вы приобрели премиум подписку за 15 ⭐!\n\nТеперь вы имеете:\n• 🎮 Эксклюзивные игры\n• 📊 Расширенную статистику\n• 💫 Особый статус");
            } else {
                User user = userManager.getUser(userId);
                message.setText("❌ Недостаточно звезд для покупки премиума!\n\nНужно: 15 ⭐\nУ вас: " + user.getStars() + " ⭐\n\nЗарабатывайте звезды побеждая в играх!");
            }
            executeMessage(message);
        }
    }

    private void handleFindGame(Long chatId, Long userId) {
        // Останавливаем предыдущий поиск если был
        if (matchmaking.isPlayerSearching(userId)) {
            matchmaking.removePlayerFromQueue(userId);
        }

        SendMessage initialMessage = new SendMessage();
        initialMessage.setChatId(chatId.toString());
        initialMessage.setText("🔍 Начинаем поиск соперника...\n\n" +
                "⏰ Максимальное время поиска: 10 сек\n" +
                "👥 Ожидаем игроков...");

        InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        List<InlineKeyboardButton> row1 = new ArrayList<>();
        InlineKeyboardButton cancelBtn = new InlineKeyboardButton();
        cancelBtn.setText("❌ Отменить поиск");
        cancelBtn.setCallbackData("menu_cancel_search");
        row1.add(cancelBtn);

        rows.add(row1);
        keyboard.setKeyboard(rows);
        initialMessage.setReplyMarkup(keyboard);

        executeMessage(initialMessage);

        // Добавляем в очередь после отправки сообщения
        matchmaking.addPlayerToQueue(userId, chatId);
    }

    // Старый метод для обратной совместимости (можно удалить после тестирования)
    private void updateGameBoard(GameSession game, Long chatId, Integer messageId) {
        updateGameBoardForPlayer(game, chatId, messageId);
    }

    private void sendMainMenu(Long chatId, Long userId) {
        User user = userManager.getUser(userId);

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());

        String premiumStatus = user.isPremium() ? "🌟 ПРЕМИУМ" : "⭐ Обычный";
        String menuText = String.format(
                "🎮 Game Bot - Главное меню\n\n" +
                        "👤 Статус: %s\n" +
                        "⭐ Звезды: %d\n" +
                        "🏆 Рейтинг: %d\n\n" +
                        "📞 Контакты: @r_rrup @YulyaRit\n\n" +
                        "Выберите действие:",
                premiumStatus, user.getStars(), user.getRating()
        );

        message.setText(menuText);

        InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        List<InlineKeyboardButton> row1 = new ArrayList<>();
        InlineKeyboardButton findGameBtn = new InlineKeyboardButton();
        findGameBtn.setText("🎮 Найти игру");
        findGameBtn.setCallbackData("menu_find_game");
        row1.add(findGameBtn);

        List<InlineKeyboardButton> row2 = new ArrayList<>();
        InlineKeyboardButton statsBtn = new InlineKeyboardButton();
        statsBtn.setText("📊 Статистика");
        statsBtn.setCallbackData("menu_stats");
        row2.add(statsBtn);

        List<InlineKeyboardButton> row3 = new ArrayList<>();
        InlineKeyboardButton premiumBtn = new InlineKeyboardButton();
        premiumBtn.setText("⭐ Премиум");
        premiumBtn.setCallbackData("menu_premium");
        row3.add(premiumBtn);

        List<InlineKeyboardButton> row4 = new ArrayList<>();
        InlineKeyboardButton helpBtn = new InlineKeyboardButton();
        helpBtn.setText("ℹ️ Помощь");
        helpBtn.setCallbackData("menu_help");
        row4.add(helpBtn);

        rows.add(row1);
        rows.add(row2);
        rows.add(row3);
        rows.add(row4);
        keyboard.setKeyboard(rows);
        message.setReplyMarkup(keyboard);

        executeMessage(message);
    }

    private void sendStatistics(Long chatId, Long userId) {
        User user = userManager.getUser(userId);
        double winRate = user.getGamesPlayed() > 0 ? (user.getWins() * 100.0 / user.getGamesPlayed()) : 0;

        String stats = String.format(
                "📊 Ваша статистика:\n\n" +
                        "🎮 Игр сыграно: %d\n" +
                        "🏆 Побед: %d\n" +
                        "📈 Винрейт: %.1f%%\n" +
                        "⭐ Рейтинг: %d\n" +
                        "🔥 Серия побед: %d\n" +
                        "💫 Рекорд серии: %d\n" +
                        "⭐ Звезд: %d\n" +
                        "🌟 Статус: %s",
                user.getGamesPlayed(),
                user.getWins(),
                winRate,
                user.getRating(),
                user.getWinStreak(),
                user.getMaxWinStreak(),
                user.getStars(),
                user.isPremium() ? "ПРЕМИУМ 🎉" : "Обычный"
        );

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(stats);
        executeMessage(message);
    }

    private void sendPremiumInfo(Long chatId, Long userId) {
        User user = userManager.getUser(userId);

        String premiumText = String.format(
                "⭐ ПРЕМИУМ ПОДПИСКА\n\n" +
                        "💎 Стоимость: 15 звезд\n" +
                        "💰 Ваши звезды: %d\n\n" +
                        "🎁 Преимущества премиума:\n" +
                        "• 🎮 Эксклюзивные игры\n" +
                        "• 📊 Расширенная статистика\n" +
                        "• 💫 Особый статус в профиле\n" +
                        "• 🚀 Приоритет в матчмейкинге\n\n" +
                        "%s",
                user.getStars(),
                user.isPremium() ? "🎉 Вы уже имеете премиум статус!" : "Нажмите купить чтобы активировать!"
        );

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(premiumText);

        if (!user.isPremium()) {
            InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
            List<List<InlineKeyboardButton>> rows = new ArrayList<>();

            List<InlineKeyboardButton> row1 = new ArrayList<>();
            InlineKeyboardButton buyBtn = new InlineKeyboardButton();
            buyBtn.setText("🛒 Купить премиум за 15 ⭐");
            buyBtn.setCallbackData("premium_buy");
            row1.add(buyBtn);

            rows.add(row1);
            keyboard.setKeyboard(rows);
            message.setReplyMarkup(keyboard);
        }

        executeMessage(message);
    }

    private void sendHelp(Long chatId) {
        String helpText = "ℹ️ Помощь по боту:\n\n" +
                "🎮 **Как играть:**\n" +
                "- Нажми 'Найти игру'\n" +
                "- Если найдутся 2 игрока - будет PvP\n" +
                "- Если только ты - игра с AI\n" +
                "- Первый игрок ходит ❌, второй ⭕\n\n" +
                "⭐ **Звезды:**\n" +
                "- Получай 1 звезду за победу\n" +
                "- Трать на премиум подписку\n\n" +
                "🤖 **AI Бот:**\n" +
                "- Умный противник\n" +
                "- Отличная тренировка\n\n" +
                "📊 **Статистика:**\n" +
                "- Следи за прогрессом\n" +
                "- Повышай рейтинг\n\n" +
                "📞 **Поддержка:**\n" +
                "@r_rrup\n" +
                "@YulyaRit";

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(helpText);
        executeMessage(message);
    }

    private void sendUnknownCommand(Long chatId) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText("❌ Неизвестная команда. Используйте меню.");
        executeMessage(message);
    }

    @Override
    public String getBotUsername() {
        return "YourGameBot";
    }
}