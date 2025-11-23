package models;

public class User {
    private Long userId;
    private String username;
    private int stars;
    private boolean isPremium;
    private int gamesPlayed;
    private int wins;
    private int rating;
    private int winStreak;
    private int maxWinStreak;

    public User() {}

    public User(Long userId, String username) {
        this.userId = userId;
        this.username = username;
        this.stars = 0;
        this.isPremium = false;
        this.rating = 1000;
    }

    public boolean buyPremium() {
        if (stars >= 15 && !isPremium) {
            stars -= 15;
            isPremium = true;
            return true;
        }
        return false;
    }

    public void addStars(int amount) {
        this.stars += amount;
    }

    public void updateStats(boolean won) {
        gamesPlayed++;
        if (won) {
            wins++;
            winStreak++;
            rating += 25;
            maxWinStreak = Math.max(maxWinStreak, winStreak);
            addStars(1);
        } else {
            winStreak = 0;
            rating = Math.max(0, rating - 15);
        }
    }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public int getStars() { return stars; }
    public void setStars(int stars) { this.stars = stars; }

    public boolean isPremium() { return isPremium; }
    public void setPremium(boolean premium) { isPremium = premium; }

    public int getGamesPlayed() { return gamesPlayed; }
    public void setGamesPlayed(int gamesPlayed) { this.gamesPlayed = gamesPlayed; }

    public int getWins() { return wins; }
    public void setWins(int wins) { this.wins = wins; }

    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }

    public int getWinStreak() { return winStreak; }
    public void setWinStreak(int winStreak) { this.winStreak = winStreak; }

    public int getMaxWinStreak() { return maxWinStreak; }
    public void setMaxWinStreak(int maxWinStreak) { this.maxWinStreak = maxWinStreak; }
}