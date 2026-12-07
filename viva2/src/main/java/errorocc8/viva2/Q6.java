/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

/**
 *
 * @author Abah
 */
import java.util.*;
public class Q6 {
    public static void main(String[] args) {
        //INPUT
        Scanner in = new Scanner(System.in);
        String commands;
        while (true) {
            System.out.print("Enter encoded route: ");
            commands = in.nextLine();
            
            if (isValid(commands)) break;
            else System.out.println("Invalid input! Try again");
        }
        
        //PROCESS
        String route = expandRoute(commands);
        int[] result = simulateRoute(route);
        
        //OUTPUT
        System.out.println("\nExpanded route: " + route);
        System.out.println("Total movement: " + route.length());
        System.out.println("Final position: (" + result[0] + ", " + result[1] + ")");
        System.out.println("Returns to origin: " + result[2]);
    }
    
    public static boolean isValid(String command) {
        int length = command.length();
        if (length < 1 || length > 100) {
            System.out.println("Command length must be 1-100");
            return false;
        }
        int sub = 0;
        
        for (int i = 0; i < length; i++) {
            char c = command.charAt(i);
            
            if (c=='U' || c=='D' || c=='L' || c=='R');
            else if (c >= '2' && c <= '9') {
                if (i+1 > command.length() || command.charAt(i+1) != '[') {
                    System.out.println("Missing closing bracket ']'");
                    return false;
                };
            }
            else if (c == '[') {
                if (i == 0 || !Character.isDigit(command.charAt(i-1))) {
                    System.out.println("Bracket missing repitition value");
                    return false;
                };
                sub++;
                if (sub == 5) {
                    System.out.println("Nesting depth reaches 5");
                    return false;
                }
            } else if (c == ']') {
                if (sub == 0) {
                    System.out.println("Missing open bracket '['");
                    return false;
                } else if (command.charAt(i-1) == '[') {
                    System.out.println("Command contain empty bracket");
                    return false;
                }
                sub--;
            } else {
                System.out.println("Command contain invalid characters");
                return false;
            };
        }
        
        if (expandRoute(command).length() > 1000) {
            System.out.println("Expanded route length exceed 1000 commands");
            return false;
        }
        
        return sub==0;
    }
    public static String duplicate(String str, int times) {
        String result = "";
        for (int i = 0; i < times; i++) result += str;
        return result;
    }
    
    public static int findClosingBracket(String encoded, int openIndex) {
        int sub = 0;
        for (int i = openIndex+1; i < encoded.length(); i++) {
            if (encoded.charAt(i) == '[') sub++;
            if (encoded.charAt(i) == ']') {
                if (sub == 0) return i;
                else sub--;
            }
        }
        return -1;
    }
    public static String expandRoute(String encoded) {
        String route = "";
        
        for (int i = 0; i < encoded.length(); i++) {
            char c = encoded.charAt(i);
            
            if (Character.isDigit(c)) {
                int closeIndex = findClosingBracket(encoded, i+1);
                String inner = encoded.substring(i+2,closeIndex);
                route += duplicate(expandRoute(inner), Integer.parseInt(c+""));
                
                i = closeIndex;
            } else if (c == '[' || c == ']');
            else route += c;
        }
        
        return route;
    }
    public static int[] simulateRoute(String route) {
        int[] result = new int[3];
        
        for (int i = 0; i < route.length(); i++) {
            switch (route.charAt(i)) {
                case 'U': 
                    result[1]++;
                    break;
                case 'D': 
                    result[1]--;
                    break;
                case 'L': 
                    result[0]--;
                    break;
                case 'R': 
                    result[0]++;
                    break;
            }
            if (result[0] == 0 && result[1] == 0) result[2]++;
        }
        
        return result;
    }
}
