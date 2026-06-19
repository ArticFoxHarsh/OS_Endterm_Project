import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        String currentDir = System.getProperty("user.dir");
        while (true) {
            System.out.print("$ ");
            String input = scanner.nextLine();
            java.util.List<String> argsList = parseCommandLine(input);
            if (argsList.isEmpty()) {
                continue;
            }
            String[] parts = argsList.toArray(new String[0]);
            String command = parts[0];

            if (command.equals("exit")) {
                System.exit(0);
            } else if (command.equals("echo")) {
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i < parts.length; i++) {
                    if (i > 1) sb.append(" ");
                    sb.append(parts[i]);
                }
                System.out.println(sb.toString());
            } else if (command.equals("pwd")) {
                System.out.println(currentDir);
            } else if (command.equals("cd")) {
                String targetDir = parts.length > 1 ? parts[1] : "~";
                if (targetDir.startsWith("~")) {
                    String home = System.getenv("HOME");
                    if (home == null) {
                        home = System.getProperty("user.home");
                    }
                    targetDir = home + targetDir.substring(1);
                }
                java.io.File file = new java.io.File(targetDir);
                if (!file.isAbsolute()) {
                    file = new java.io.File(currentDir, targetDir);
                }
                try {
                    if (file.exists() && file.isDirectory()) {
                        currentDir = file.getCanonicalPath();
                    } else {
                        System.out.println("cd: " + (parts.length > 1 ? parts[1] : "~") + ": No such file or directory");
                    }
                } catch (Exception e) {
                    System.out.println("cd: " + (parts.length > 1 ? parts[1] : "~") + ": No such file or directory");
                }
            } else if (command.equals("type")) {
                if (parts.length < 2) {
                    System.out.println("type: missing operand");
                } else {
                    String arg = parts[1];
                    java.util.List<String> builtins = java.util.Arrays.asList("echo", "exit", "type", "pwd", "cd");
                    if (builtins.contains(arg)) {
                        System.out.println(arg + " is a shell builtin");
                    } else {
                        String path = getPath(arg);
                        if (path != null) {
                            System.out.println(arg + " is " + path);
                        } else {
                            System.out.println(arg + ": not found");
                        }
                    }
                }
            } else {
                String path = getPath(command);
                if (path != null) {
                    try {
                        java.util.List<String> commandList = new java.util.ArrayList<>();
                        commandList.add(command);
                        for (int i = 1; i < parts.length; i++) {
                            commandList.add(parts[i]);
                        }
                        ProcessBuilder pb = new ProcessBuilder(commandList);
                        pb.directory(new java.io.File(currentDir));
                        pb.inheritIO();
                        Process process = pb.start();
                        process.waitFor();
                    } catch (Exception e) {
                        System.out.println(command + ": command not found");
                    }
                } else {
                    System.out.println(command + ": command not found");
                }
            }
        }
    }

    private static java.util.List<String> parseCommandLine(String input) {
        java.util.List<String> args = new java.util.ArrayList<>();
        StringBuilder currentArg = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean argStarted = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (inSingleQuotes) {
                if (c == '\'') {
                    inSingleQuotes = false;
                } else {
                    currentArg.append(c);
                }
            } else if (inDoubleQuotes) {
                if (c == '\\') {
                    if (i + 1 < input.length()) {
                        char next = input.charAt(i + 1);
                        if (next == '"' || next == '\\' || next == '$' || next == '`') {
                            currentArg.append(next);
                            i++;
                        } else {
                            currentArg.append(c);
                        }
                    } else {
                        currentArg.append(c);
                    }
                } else if (c == '"') {
                    inDoubleQuotes = false;
                } else {
                    currentArg.append(c);
                }
            } else {
                if (c == '\\') {
                    if (i + 1 < input.length()) {
                        currentArg.append(input.charAt(i + 1));
                        i++;
                        argStarted = true;
                    }
                } else if (c == '\'') {
                    inSingleQuotes = true;
                    argStarted = true;
                } else if (c == '"') {
                    inDoubleQuotes = true;
                    argStarted = true;
                } else if (Character.isWhitespace(c)) {
                    if (argStarted) {
                        args.add(currentArg.toString());
                        currentArg.setLength(0);
                        argStarted = false;
                    }
                } else {
                    currentArg.append(c);
                    argStarted = true;
                }
            }
        }
        if (argStarted) {
            args.add(currentArg.toString());
        }
        return args;
    }

    private static String getPath(String command) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) {
            return null;
        }
        String[] directories = pathEnv.split(java.io.File.pathSeparator);
        for (String directory : directories) {
            java.io.File file = new java.io.File(directory, command);
            if (file.exists() && file.isFile() && file.canExecute()) {
                return file.getAbsolutePath();
            }
        }
        return null;
    }
}
