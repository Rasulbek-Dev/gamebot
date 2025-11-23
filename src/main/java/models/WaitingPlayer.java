package models;

public class WaitingPlayer {
    private Long userId;
    private Long chatId;
    private long joinedAt;

    public WaitingPlayer(Long userId, Long chatId) {
        this.userId = userId;
        this.chatId = chatId;
        this.joinedAt = System.currentTimeMillis();
    }

    public Long getUserId() { return userId; }
    public Long getChatId() { return chatId; }
    public long getJoinedAt() { return joinedAt; }
}