package games;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import enums.GameType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class TicTacToeGame extends GameSession {
    private String[][] board = new String[3][3];
    private boolean player1Turn = true;
    private int movesCount = 0;
    private AIPlayer aiPlayer;
    private Random random = new Random();

    public TicTacToeGame(String gameId, Long player1, Long player2, Long chatId1, Long chatId2, boolean vsAI) {
        super(gameId, player1, player2, chatId1, chatId2, GameType.TIC_TAC_TOE, vsAI);
        initializeBoard();
        if (vsAI) {
            this.aiPlayer = new AIPlayer();
        }
    }

    private void initializeBoard() {
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                board[i][j] = " ";
            }
        }
    }

    @Override
    public void handleAction(Long userId, String action, String param) {
        if (gameOver) return;

        boolean isCurrentPlayer = (player1Turn && userId.equals(player1)) ||
                (!player1Turn && userId.equals(player2));

        if (!isCurrentPlayer) return;

        if (action.equals("move")) {
            String[] coords = param.split(",");
            int x = Integer.parseInt(coords[0]);
            int y = Integer.parseInt(coords[1]);

            makeMove(x, y, player1Turn ? "❌" : "⭕");
        }
    }

    private boolean makeMove(int x, int y, String symbol) {
        if (board[x][y].equals(" ")) {
            board[x][y] = symbol;
            movesCount++;

            System.out.println("🎯 Move made: " + symbol + " at " + x + "," + y);
            System.out.println("🔄 Player1 turn was: " + player1Turn);

            if (checkWin(x, y)) {
                gameOver = true;
                winner = symbol.equals("❌") ? player1 : player2;
                System.out.println("🏆 Winner detected: " + winner);
            } else if (movesCount == 9) {
                gameOver = true;
                System.out.println("🤝 Draw detected");
            } else {
                player1Turn = !player1Turn;
                System.out.println("🔄 Now Player1 turn: " + player1Turn);
            }
            return true;
        }
        System.out.println("❌ Invalid move: cell not empty");
        return false;
    }

    @Override
    public void makeAIMove() {
        if (gameOver || !vsAI || player1Turn) return;

        try {
            // Уменьшаем задержку для скорости
            Thread.sleep(500); // 0.5 секунды вместо 1

            int[] move = aiPlayer.findBestMove(board);
            if (move != null) {
                boolean moveMade = makeMove(move[0], move[1], "⭕");
                if (moveMade) {
                    System.out.println("🤖 AI made move: " + move[0] + "," + move[1]);
                }
            }
        } catch (InterruptedException e) {
            System.err.println("❌ AI move interrupted: " + e.getMessage());
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            System.err.println("❌ Error in AI move: " + e.getMessage());
        }
    }
    private boolean checkWin(int x, int y) {
        String symbol = board[x][y];

        if (board[x][0].equals(symbol) && board[x][1].equals(symbol) && board[x][2].equals(symbol))
            return true;

        if (board[0][y].equals(symbol) && board[1][y].equals(symbol) && board[2][y].equals(symbol))
            return true;

        if (x == y && board[0][0].equals(symbol) && board[1][1].equals(symbol) && board[2][2].equals(symbol))
            return true;

        if (x + y == 2 && board[0][2].equals(symbol) && board[1][1].equals(symbol) && board[2][0].equals(symbol))
            return true;

        return false;
    }

    @Override
    public String getBoardState() {
        StringBuilder sb = new StringBuilder();
        sb.append("🎮 Крестики-нолики\n\n");

        if (vsAI) {
            sb.append("🤖 Противник: ").append("AI Бот\n");
        }

        if (gameOver) {
            if (winner != null) {
                if (vsAI && winner.equals(player1)) {
                    sb.append("🎉 Ты победил AI!\n\n");
                } else if (vsAI) {
                    sb.append("😞 AI победил!\n\n");
                } else {
                    sb.append("🏆 Победитель: ").append(winner.equals(player1) ? "Игрок 1" : "Игрок 2").append("\n\n");
                }
            } else {
                sb.append("🤝 Ничья!\n\n");
            }
        } else {
            if (vsAI) {
                sb.append("Ход: ").append(player1Turn ? "❌ Твой ход" : "⭕ AI думает...").append("\n\n");
            } else {
                sb.append("Ход: ").append(player1Turn ? "❌ Игрок 1" : "⭕ Игрок 2").append("\n\n");
            }
        }

        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                sb.append(board[i][j]);
                if (j < 2) sb.append("│");
            }
            if (i < 2) sb.append("\n──┼───┼──\n");
        }

        sb.append("\n\n⭐ Звезды: получай 1 звезду за победу!");

        return sb.toString();
    }

    @Override
    public InlineKeyboardMarkup getKeyboard() {
        InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        for (int i = 0; i < 3; i++) {
            List<InlineKeyboardButton> row = new ArrayList<>();
            for (int j = 0; j < 3; j++) {
                InlineKeyboardButton button = new InlineKeyboardButton();
                button.setText(board[i][j].equals(" ") ? "•" : board[i][j]);

                // Формируем правильный callback_data
                if (!gameOver && board[i][j].equals(" ") && (!vsAI || (vsAI && player1Turn))) {
                    // Формат: game_TIMESTAMP_PLAYER1_PLAYER2_move_X,Y
                    button.setCallbackData(gameId + "_move_" + i + "," + j);
                } else {
                    button.setCallbackData("game_empty");
                }
                row.add(button);
            }
            rows.add(row);
        }

        List<InlineKeyboardButton> menuRow = new ArrayList<>();
        InlineKeyboardButton menuBtn = new InlineKeyboardButton();
        menuBtn.setText("📋 В меню");
        menuBtn.setCallbackData("menu_main");
        menuRow.add(menuBtn);
        rows.add(menuRow);

        keyboard.setKeyboard(rows);
        return keyboard;
    }
    @Override
    public boolean isPlayer1Turn() {
        return player1Turn;
    }
}