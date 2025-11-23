package games;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import enums.GameType;

public abstract class GameSession {
    protected String gameId;
    protected Long player1;
    protected Long player2;
    protected Long chatId1;
    protected Long chatId2;
    protected boolean gameOver;
    protected Long winner;
    protected long createdAt;
    protected GameType gameType;
    protected boolean vsAI;

    public GameSession(String gameId, Long player1, Long player2, Long chatId1, Long chatId2, GameType gameType, boolean vsAI) {
        this.gameId = gameId;
        this.player1 = player1;
        this.player2 = player2;
        this.chatId1 = chatId1;
        this.chatId2 = chatId2;
        this.gameType = gameType;
        this.vsAI = vsAI;
        this.createdAt = System.currentTimeMillis();
    }

    public abstract void handleAction(Long userId, String action, String param);
    public abstract String getBoardState();
    public abstract InlineKeyboardMarkup getKeyboard();
    public abstract void makeAIMove();

    public boolean isPlayerInGame(Long userId) {
        return userId.equals(player1) || userId.equals(player2);
    }

    public boolean isVsAI() { return vsAI; }
    public boolean isGameOver() { return gameOver; }
    public Long getWinner() { return winner; }
    public long getCreatedAt() { return createdAt; }
    public String getGameId() { return gameId; }
    public Long getPlayer1() { return player1; }
    public Long getPlayer2() { return player2; }
    public GameType getGameType() { return gameType; }
    // Добавьте эти методы:
    public Long getChatId1() { return chatId1; }
    public Long getChatId2() { return chatId2; }

    // Метод для принудительного обновления доски
    public void forceBoardUpdate() {
        // Можно добавить логику если нужно
    }
    public boolean isPlayer1Turn() {
        return true;
    }
}