package games;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class AIPlayer {
    private Random random = new Random();

    public int[] findBestMove(String[][] board) {
        // 1. Попробовать выиграть
        int[] winningMove = findWinningMove(board, "⭕");
        if (winningMove != null) return winningMove;

        // 2. Блокировать выигрыш противника
        int[] blockMove = findWinningMove(board, "❌");
        if (blockMove != null) return blockMove;

        // 3. Занять центр если свободен
        if (board[1][1].equals(" ")) return new int[]{1, 1};

        // 4. Занять угол
        int[][] corners = {{0,0}, {0,2}, {2,0}, {2,2}};
        for (int[] corner : corners) {
            if (board[corner[0]][corner[1]].equals(" ")) {
                return corner;
            }
        }

        // 5. Случайный ход
        return findRandomMove(board);
    }

    private int[] findWinningMove(String[][] board, String symbol) {
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                if (board[i][j].equals(" ")) {
                    board[i][j] = symbol;
                    if (checkWinSimulation(board, i, j)) {
                        board[i][j] = " ";
                        return new int[]{i, j};
                    }
                    board[i][j] = " ";
                }
            }
        }
        return null;
    }

    private boolean checkWinSimulation(String[][] board, int x, int y) {
        String symbol = board[x][y];

        // Проверка строк
        if (board[x][0].equals(symbol) && board[x][1].equals(symbol) && board[x][2].equals(symbol))
            return true;

        // Проверка столбцов
        if (board[0][y].equals(symbol) && board[1][y].equals(symbol) && board[2][y].equals(symbol))
            return true;

        // Проверка диагоналей
        if (x == y && board[0][0].equals(symbol) && board[1][1].equals(symbol) && board[2][2].equals(symbol))
            return true;

        if (x + y == 2 && board[0][2].equals(symbol) && board[1][1].equals(symbol) && board[2][0].equals(symbol))
            return true;

        return false;
    }

    private int[] findRandomMove(String[][] board) {
        List<int[]> availableMoves = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                if (board[i][j].equals(" ")) {
                    availableMoves.add(new int[]{i, j});
                }
            }
        }
        return availableMoves.isEmpty() ? null : availableMoves.get(random.nextInt(availableMoves.size()));
    }
}