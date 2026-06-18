import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.print("$ ");
            String input = scanner.nextLine();
            if (input.equals("exit") || input.startsWith("exit ")) {
                System.exit(0);
            } else if (input.equals("echo")) {
                System.out.println();
            } else if (input.startsWith("echo ")) {
                System.out.println(input.substring(5));
            } else if (input.equals("type") || input.startsWith("type ")) {
                String arg = input.equals("type") ? "" : input.substring(5).trim();
                java.util.List<String> builtins = java.util.Arrays.asList("echo", "exit", "type");
                if (builtins.contains(arg)) {
                    System.out.println(arg + " is a shell builtin");
                } else {
                    System.out.println(arg + ": not found");
                }
            } else {
                System.out.println(input + ": command not found");
            }
        }
    }
}
