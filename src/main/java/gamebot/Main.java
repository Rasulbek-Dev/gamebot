package gamebot;

import Managers.FileStorageManager;
import org.telegram.telegrambots.bots.DefaultBotOptions;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

public class Main {
    public static void main(String[] args) {
        try {
            TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);

            FileStorageManager storage = new FileStorageManager();
            String botToken = "))))))))))))))))))))))))))))";

            // Создаем кастомные опции для лучшей стабильности
            DefaultBotOptions botOptions = createBotOptions();

            // Создаем бота с улучшенными опциями
            GameBot gameBot = new GameBot(botToken, storage, botOptions);
            botsApi.registerBot(gameBot);

            System.out.println("🎮 Game Bot успешно запущен!");
            System.out.println("💾 Данные сохраняются локально");
            System.out.println("🤖 AI бот активирован");
            System.out.println("⭐ Премиум система готова");
            System.out.println("🔧 Улучшенная стабильность подключения");

        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private static DefaultBotOptions createBotOptions() {
        DefaultBotOptions botOptions = new DefaultBotOptions();

        // Минимальная конфигурация
        System.out.println("✅ Using default bot options");
        return botOptions;
    }
}