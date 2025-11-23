package Managers;

import models.User;
import java.util.concurrent.ConcurrentHashMap;

public class UserManager {
    private ConcurrentHashMap<Long, User> users;
    private FileStorageManager storage;

    public UserManager(FileStorageManager storage) {
        this.storage = storage;
        this.users = storage.loadUsers();
        this.storage.startAutoSave(users);
    }

    public User createUserIfNotExists(Long userId, String username) {
        User user = users.computeIfAbsent(userId, id -> new User(userId, username));
        return user;
    }

    public User getUser(Long userId) {
        return users.get(userId);
    }

    public void updateUserStats(Long userId, boolean won) {
        User user = users.get(userId);
        if (user != null) {
            user.updateStats(won);
        }
    }

    public boolean buyPremium(Long userId) {
        User user = users.get(userId);
        if (user != null) {
            return user.buyPremium();
        }
        return false;
    }

    public void addStars(Long userId, int amount) {
        User user = users.get(userId);
        if (user != null) {
            user.addStars(amount);
        }
    }

    public ConcurrentHashMap<Long, User> getUsersMap() {
        return users;
    }
}