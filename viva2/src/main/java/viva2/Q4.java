package viva2;
import java.util.*;
public class Q4 {
    public static void main(String[] args) {
        //INPUT
        Scanner in = new Scanner(System.in);
        
        int ptcp;
        while (true) {
            System.out.print("Enter number of participants: ");
            
            try {
                ptcp = in.nextInt();
                if (ptcp < 2 || ptcp > 10) System.out.println("Invalid number, enter number 2-10");
                else break;
            } catch(InputMismatchException e) {
                System.out.println("Invalid input, enter a number 2-10");
                in.nextLine();
            }
        }
        
        int ws;
        while (true) {
            System.out.print("Enter number of workshops: ");
            
            try {
                ws = in.nextInt();
                if (ws < 2 || ws > 5) System.out.println("Invalid number, enter number 2-5");
                else break;
            } catch(InputMismatchException e) {
                System.out.println("Invalid input, enter a number 2-5");
                in.nextLine();
            }
        }
        in.nextLine();
        
        int[][] ratings = new int[ptcp][ws];
        
        for (int i = 0; i < ptcp; i++) {
            String input;
            while (true) {
                int ii = i+1;
                System.out.print("Participant " + ii + " ratings: ");
                input = in.nextLine();
                
                String[] splitInput = input.trim().split("\\s+");
                
                if (splitInput.length != ws) {
                    System.out.println("Ratings amount must be " + ws);
                    continue;
                }
                
                boolean inputValid = true;
                for (String snum: splitInput) {
                    if (!snum.matches("[1-5]")) inputValid = false;
                }
                
                if (inputValid) {
                    for (int j = 0; j < ws; j++) ratings[i][j] = Integer.parseInt(splitInput[j]);
                    break;
                } else System.out.println("Invalid number, rating must be an integer 1-5");
            }
        }
        
        // PROCESSING
        System.out.println("\nWorkshop  Average  Positive (%)  Target");
        double[] wsAverages = calculateWorkshopAverages(ratings);
        for (int i = 0; i < ratings[0].length; i++) {
            double positive = calculatePositivePercentage(ratings, i);
            String target = (positive >= 75) ? "Achieved" : "Not achieved";
            System.out.printf("%-9d %-8.2f %-13.2f %s%n", i+1, wsAverages[i], positive, target);
        }
        System.out.println("\nBest workshop: Workshop " + (findBestWorkshop(wsAverages)+1));
        System.out.println("Most satisfied participant: Participant " + (findMostSatisfiedParticipant(ratings)+1));
    }
    
    public static double[] calculateWorkshopAverages(int[][] ratings) {
        int row = ratings.length, col = ratings[0].length;
        double[] result = new double[col];
        
        for (int i = 0; i < col; i++) {
            double sum = 0;
            for (int j = 0; j < row; j++) sum += ratings[j][i];
            result[i] = sum/row;
        }
              
        return result;
    }
    
    public static double calculatePositivePercentage(int[][] ratings, int workShopIndex) {
        int row = ratings.length, col = ratings[0].length;
        double total = 0;
        
        for (int i = 0; i < row; i++) if (ratings[i][workShopIndex] >= 4) total++;
              
        return (total/row)*100;
    }
    
    public static int findBestWorkshop(double[] averages) {
        int bestIndex = 0;
        
        for (int i = 1; i < averages.length; i++) if (averages[i] > averages[bestIndex]) bestIndex = i;
        
        return bestIndex;
    }
    
    public static int findMostSatisfiedParticipant(int[][] ratings) {
        int row = ratings.length, col = ratings[0].length;
        int bestPtcp = 0;
        double[] ratingAverage = new double[row];
        
        for (int i = 0; i < row; i++) {
            double sum = 0;
            for (int j = 0; j < col; j++) sum += ratings[i][j];
            
            double avr = sum/col;
            if (avr > ratingAverage[bestPtcp]) bestPtcp = i;
            ratingAverage[i] = avr;
        }
        
        return bestPtcp;
    }
}
