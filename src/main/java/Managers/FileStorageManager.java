package Managers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import models.User;

import java.io.*;
import java.util.concurrent.ConcurrentHashMap;

public class FileStorageManager {
    private static final String USERS_FILE = "users_data.json";
    private ObjectMapper mapper = new ObjectMapper();

    public void saveUsers(ConcurrentHashMap<Long, User> users) {
        try {
            mapper.writeValue(new File(USERS_FILE), users);
        } catch (IOException e) {
            System.err.println("Ошибка сохранения пользователей: " + e.getMessage());
        }
    }

    public ConcurrentHashMap<Long, User> loadUsers() {
        try {
            File file = new File(USERS_FILE);
            if (file.exists()) {
                return mapper.readValue(file, new TypeReference<ConcurrentHashMap<Long, User>>() {});
            }
        } catch (IOException e) {
            System.err.println("Ошибка загрузки пользователей: " + e.getMessage());
        }
        return new ConcurrentHashMap<>();
    }

    public void startAutoSave(ConcurrentHashMap<Long, User> users) {
        Thread autoSaveThread = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(5 * 60 * 1000);
                    saveUsers(users);
                    System.out.println("✅ Данные пользователей автосохранены");
                } catch (InterruptedException e) {
                    break;
                }
            }
        });
        autoSaveThread.setDaemon(true);
        autoSaveThread.start();
    }
}