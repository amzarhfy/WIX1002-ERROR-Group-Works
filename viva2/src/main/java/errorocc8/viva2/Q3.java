package viva_2;

import java.util.Scanner;
public class Q3{
    public static int[] calculateScores(int[] brightness){
        int n = brightness.length;
        int[] scores = new int[n];
        
        for (int i = 0; i < n; i++){
            int previous = brightness[(i - 1 + n) % n];
            int current = brightness[i];
            int next = brightness[(i + 1) % n];
            scores[i] = previous + current + next;
        }
        return scores;
    }

    public static int findDarkestLight(int[] scores){
        int lowest = scores[0];
        int darkestIndex = 0;
        for (int i = 1; i < scores.length; i++){
            if (scores[i] < lowest){
                lowest = scores[i];
                darkestIndex = i;
            }
        }
        return darkestIndex;
    }

    public static int longestFaultyRun(int[] brightness){
        int n = brightness.length;
        int maxRun = 0;
        int currentRun = 0;
        boolean allZero = true;
        for (int i = 0; i < n; i++){
            if (brightness[i] != 0){
                allZero = false;
                break;
            }
        }
        
        if (allZero){
            return n;
        }

        for (int i = 0; i < 2 * n; i++){
            if (brightness[i % n] == 0){
                currentRun++;
                if (currentRun > maxRun){
                    maxRun = currentRun;
                }

                // Each physical light can only be counted once
                if (currentRun > n){
                    currentRun = n;
                }
            } else {
                currentRun = 0;
            }
        }
        return maxRun;
    }

    public static void main(String[] args){
        Scanner sc = new Scanner(System.in);
        int n;
        do {
            System.out.print("Enter number of lights (3-20): ");
            n = sc.nextInt();
            if (n < 3 || n > 20){
                System.out.println("Invalid input! Enter a number between 3 and 20.");
            }
        }while (n < 3 || n > 20);

        int[] brightness = new int[n];
        for (int i = 0; i < n; i++) {
            do {
                System.out.print("Enter brightness for Light " + (i + 1) + " (0-100): ");
                brightness[i] = sc.nextInt();
                if (brightness[i] < 0 || brightness[i] > 100){
                    System.out.println("Invalid input! Enter a value between 0 and 100.");
                }
            }while (brightness[i] < 0 || brightness[i] > 100);
        }

        int[] scores = calculateScores(brightness);
        System.out.print("\nNeighbourhood scores: ");
        for (int i = 0; i < scores.length; i++){
            System.out.print(scores[i] + " ");
        }

        int darkestIndex = findDarkestLight(scores);
        System.out.println("\nDarkest neighbourhood: Light " + (darkestIndex + 1));
        System.out.println("Lowest score: " + scores[darkestIndex]);

        int longestRun = longestFaultyRun(brightness);
        System.out.println("Longest faulty sequence: " + longestRun);

        sc.close();
    }
}

