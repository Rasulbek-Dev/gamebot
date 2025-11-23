package models;

import enums.GameType;

public class GameMeta {
    private String gameId;
    private Long player1;
    private Long player2;
    private Long chatId1;
    private Long chatId2;
    private boolean gameOver;
    private Long winner;
    private long createdAt;
    private GameType gameType;
    private boolean vsAI;

    public GameMeta(String gameId, Long player1, Long player2, GameType gameType, boolean vsAI) {
        this.gameId = gameId;
        this.player1 = player1;
        this.player2 = player2;
        this.gameType = gameType;
        this.vsAI = vsAI;
        this.createdAt = System.currentTimeMillis();
    }

    public String getGameId() { return gameId; }
    public Long getPlayer1() { return player1; }
    public Long getPlayer2() { return player2; }
    public GameType getGameType() { return gameType; }
    public boolean isVsAI() { return vsAI; }
    public boolean isGameOver() { return gameOver; }
    public void setGameOver(boolean gameOver) { this.gameOver = gameOver; }
    public Long getWinner() { return winner; }
    public void setWinner(Long winner) { this.winner = winner; }
    public long getCreatedAt() { return createdAt; }
}