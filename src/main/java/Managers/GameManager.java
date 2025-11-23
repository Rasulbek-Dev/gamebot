package Managers;

import games.GameSession;
import games.TicTacToeGame;
import enums.GameType;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class GameManager {
    private ConcurrentHashMap<String, GameSession> activeGames;
    private ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

    public GameManager() {
        this.activeGames = new ConcurrentHashMap<>();
        scheduler.scheduleAtFixedRate(this::cleanupOldGames, 5, 5, TimeUnit.MINUTES);
    }

    public GameSession createGame(Long player1, Long player2, Long chatId1, Long chatId2, boolean vsAI) {
        String gameId = "game_" + System.currentTimeMillis() + "_" + player1 + "_" + player2;
        GameSession game = new TicTacToeGame(gameId, player1, player2, chatId1, chatId2, vsAI);
        activeGames.put(gameId, game);

        System.out.println("🎯 Created new game: " + gameId);
        System.out.println("👥 Players: " + player1 + " vs " + player2);
        System.out.println("💬 Chats: " + chatId1 + " and " + chatId2);
        System.out.println("🤖 VS AI: " + vsAI);
        System.out.println("📊 Total active games: " + activeGames.size());

        return game;
    }

    public GameSession getGame(String gameId) {
        GameSession game = activeGames.get(gameId);
        if (game == null) {
            System.out.println("❌ Game not found: " + gameId);
            System.out.println("📋 Available games: " + String.join(", ", activeGames.keySet()));
        } else {
            System.out.println("✅ Game found: " + gameId);
        }
        return game;
    }

    public void endGame(String gameId) {
        GameSession game = activeGames.remove(gameId);
        if (game != null) {
            System.out.println("🗑️ Game ended: " + gameId);
            System.out.println("📊 Remaining active games: " + activeGames.size());
        }
    }

    public ConcurrentHashMap<String, GameSession> getActiveGames() {
        return activeGames;
    }

    private void cleanupOldGames() {
        long currentTime = System.currentTimeMillis();
        int removedCount = 0;

        for (String gameId : activeGames.keySet()) {
            GameSession game = activeGames.get(gameId);
            if (game != null && currentTime - game.getCreatedAt() > 30 * 60 * 1000) {
                activeGames.remove(gameId);
                removedCount++;
                System.out.println("🧹 Cleaned up old game: " + gameId);
            }
        }

        if (removedCount > 0) {
            System.out.println("🧹 Total games cleaned: " + removedCount);
        }
    }
}