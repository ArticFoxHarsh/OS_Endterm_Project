import java.util.Scanner;

public class Main {

    static class BackgroundJob {
        int jobNo;
        long pid;
        String command;
        Process process;
        String status;

        BackgroundJob(int jobNo, long pid, String command, Process process) {
            this.jobNo = jobNo;
            this.pid = pid;
            this.command = command;
            this.process = process;
            this.status = "Running";
        }
    }

    private static java.util.List<BackgroundJob> jobsList = new java.util.ArrayList<>();

    private static void reapJobs(boolean printAll) {
        try { Thread.sleep(20); } catch (Exception e) {}
        java.util.List<Integer> transitionedJobNumbers = new java.util.ArrayList<>();
        for (BackgroundJob job : jobsList) {
            if (job.status.equals("Running") && !job.process.isAlive()) {
                job.status = "Done";
                transitionedJobNumbers.add(job.jobNo);
            }
        }

        if (!printAll && transitionedJobNumbers.isEmpty()) {
            return;
        }

        for (int i = 0; i < jobsList.size(); i++) {
            BackgroundJob job = jobsList.get(i);
            boolean shouldPrint = printAll || transitionedJobNumbers.contains(job.jobNo);
            if (shouldPrint) {
                char marker = ' ';
                if (i == jobsList.size() - 1) {
                    marker = '+';
                } else if (i == jobsList.size() - 2) {
                    marker = '-';
                }
                String statusStr = String.format("%-24s", job.status);
                String cmdToPrint = job.command;
                if (job.status.equals("Running")) {
                    cmdToPrint += " &";
                }
                System.out.println("[" + job.jobNo + "]" + marker + "  " + statusStr + cmdToPrint);
            }
        }

        java.util.List<BackgroundJob> remainingJobs = new java.util.ArrayList<>();
        for (BackgroundJob job : jobsList) {
            if (!job.status.equals("Done")) {
                remainingJobs.add(job);
            }
        }
        jobsList = remainingJobs;
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--subshell")) {
            String[] subshellParts = new String[args.length - 1];
            System.arraycopy(args, 1, subshellParts, 0, subshellParts.length);
            executeSubshellCommand(subshellParts);
            return;
        }

        Scanner scanner = new Scanner(System.in);
        String currentDir = System.getProperty("user.dir");
        while (true) {
            reapJobs(false);
            System.out.print("$ ");
            String input = scanner.nextLine();
            java.util.List<String> argsList = parseCommandLine(input);
            if (argsList.isEmpty()) {
                continue;
            }

            boolean runInBackground = false;
            if (argsList.get(argsList.size() - 1).equals("&")) {
                runInBackground = true;
                argsList.remove(argsList.size() - 1);
            }
            if (argsList.isEmpty()) {
                continue;
            }

            // Check for Pipeline
            int pipeIndex = argsList.indexOf("|");
            if (pipeIndex != -1) {
                java.util.List<String> cmd1Args = new java.util.ArrayList<>(argsList.subList(0, pipeIndex));
                java.util.List<String> cmd2Args = new java.util.ArrayList<>(argsList.subList(pipeIndex + 1, argsList.size()));

                String redirectFile1 = null;
                boolean appendRedirect1 = false;
                boolean redirectStderr1 = false;
                boolean redirectStdout1 = false;
                int redirectIndex1 = -1;
                for (int i = 0; i < cmd1Args.size(); i++) {
                    String arg = cmd1Args.get(i);
                    if (arg.equals(">") || arg.equals("1>")) {
                        redirectIndex1 = i;
                        redirectStdout1 = true;
                        appendRedirect1 = false;
                        break;
                    } else if (arg.equals(">>") || arg.equals("1>>")) {
                        redirectIndex1 = i;
                        redirectStdout1 = true;
                        appendRedirect1 = true;
                        break;
                    } else if (arg.equals("2>")) {
                        redirectIndex1 = i;
                        redirectStderr1 = true;
                        appendRedirect1 = false;
                        break;
                    } else if (arg.equals("2>>")) {
                        redirectIndex1 = i;
                        redirectStderr1 = true;
                        appendRedirect1 = true;
                        break;
                    }
                }
                if (redirectIndex1 != -1 && redirectIndex1 + 1 < cmd1Args.size()) {
                    redirectFile1 = cmd1Args.get(redirectIndex1 + 1);
                    cmd1Args.remove(redirectIndex1 + 1);
                    cmd1Args.remove(redirectIndex1);
                }

                String redirectFile2 = null;
                boolean appendRedirect2 = false;
                boolean redirectStderr2 = false;
                boolean redirectStdout2 = false;
                int redirectIndex2 = -1;
                for (int i = 0; i < cmd2Args.size(); i++) {
                    String arg = cmd2Args.get(i);
                    if (arg.equals(">") || arg.equals("1>")) {
                        redirectIndex2 = i;
                        redirectStdout2 = true;
                        appendRedirect2 = false;
                        break;
                    } else if (arg.equals(">>") || arg.equals("1>>")) {
                        redirectIndex2 = i;
                        redirectStdout2 = true;
                        appendRedirect2 = true;
                        break;
                    } else if (arg.equals("2>")) {
                        redirectIndex2 = i;
                        redirectStderr2 = true;
                        appendRedirect2 = false;
                        break;
                    } else if (arg.equals("2>>")) {
                        redirectIndex2 = i;
                        redirectStderr2 = true;
                        appendRedirect2 = true;
                        break;
                    }
                }
                if (redirectIndex2 != -1 && redirectIndex2 + 1 < cmd2Args.size()) {
                    redirectFile2 = cmd2Args.get(redirectIndex2 + 1);
                    cmd2Args.remove(redirectIndex2 + 1);
                    cmd2Args.remove(redirectIndex2);
                }

                if (cmd1Args.isEmpty() || cmd2Args.isEmpty()) {
                    System.err.println("Pipeline missing command");
                    continue;
                }

                String cmd1Name = cmd1Args.get(0);
                String cmd2Name = cmd2Args.get(0);

                String path1 = isBuiltin(cmd1Name) ? "" : getPath(cmd1Name);
                String path2 = isBuiltin(cmd2Name) ? "" : getPath(cmd2Name);

                if (path1 == null) {
                    System.err.println(cmd1Name + ": command not found");
                    continue;
                }
                if (path2 == null) {
                    System.err.println(cmd2Name + ": command not found");
                    continue;
                }

                try {
                    String javaHome = System.getProperty("java.home");
                    String javaBin = javaHome + java.io.File.separator + "bin" + java.io.File.separator + "java";
                    if (System.getProperty("os.name").toLowerCase().contains("win")) {
                        javaBin += ".exe";
                    }
                    String classpath = System.getProperty("java.class.path");

                    ProcessBuilder pb1;
                    if (isBuiltin(cmd1Name)) {
                        java.util.List<String> subshellCmd = new java.util.ArrayList<>();
                        subshellCmd.add(javaBin);
                        subshellCmd.add("-cp");
                        subshellCmd.add(classpath);
                        subshellCmd.add("Main");
                        subshellCmd.add("--subshell");
                        subshellCmd.addAll(cmd1Args);
                        pb1 = new ProcessBuilder(subshellCmd);
                    } else {
                        pb1 = new ProcessBuilder(cmd1Args);
                    }
                    pb1.directory(new java.io.File(currentDir));
                    pb1.redirectInput(ProcessBuilder.Redirect.INHERIT);

                    if (redirectStderr1 && redirectFile1 != null) {
                        java.io.File file = new java.io.File(redirectFile1);
                        if (!file.isAbsolute()) {
                            file = new java.io.File(currentDir, redirectFile1);
                        }
                        if (appendRedirect1) {
                            pb1.redirectError(ProcessBuilder.Redirect.appendTo(file));
                        } else {
                            pb1.redirectError(file);
                        }
                    } else {
                        pb1.redirectError(ProcessBuilder.Redirect.INHERIT);
                    }

                    ProcessBuilder pb2;
                    if (isBuiltin(cmd2Name)) {
                        java.util.List<String> subshellCmd = new java.util.ArrayList<>();
                        subshellCmd.add(javaBin);
                        subshellCmd.add("-cp");
                        subshellCmd.add(classpath);
                        subshellCmd.add("Main");
                        subshellCmd.add("--subshell");
                        subshellCmd.addAll(cmd2Args);
                        pb2 = new ProcessBuilder(subshellCmd);
                    } else {
                        pb2 = new ProcessBuilder(cmd2Args);
                    }
                    pb2.directory(new java.io.File(currentDir));

                    if (redirectStdout2 && redirectFile2 != null) {
                        java.io.File file = new java.io.File(redirectFile2);
                        if (!file.isAbsolute()) {
                            file = new java.io.File(currentDir, redirectFile2);
                        }
                        if (appendRedirect2) {
                            pb2.redirectOutput(ProcessBuilder.Redirect.appendTo(file));
                        } else {
                            pb2.redirectOutput(file);
                        }
                    } else {
                        pb2.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }

                    if (redirectStderr2 && redirectFile2 != null) {
                        java.io.File file = new java.io.File(redirectFile2);
                        if (!file.isAbsolute()) {
                            file = new java.io.File(currentDir, redirectFile2);
                        }
                        if (appendRedirect2) {
                            pb2.redirectError(ProcessBuilder.Redirect.appendTo(file));
                        } else {
                            pb2.redirectError(file);
                        }
                    } else {
                        pb2.redirectError(ProcessBuilder.Redirect.INHERIT);
                    }

                    java.util.List<Process> processes = ProcessBuilder.startPipeline(java.util.Arrays.asList(pb1, pb2));

                    if (runInBackground) {
                        int jobNo;
                        if (jobsList.isEmpty()) {
                            jobNo = 1;
                        } else {
                            int maxJobNo = 0;
                            for (BackgroundJob job : jobsList) {
                                if (job.jobNo > maxJobNo) {
                                    maxJobNo = job.jobNo;
                                }
                            }
                            jobNo = maxJobNo + 1;
                        }
                        String jobCommand = input.trim();
                        if (jobCommand.endsWith("&")) {
                            jobCommand = jobCommand.substring(0, jobCommand.length() - 1).trim();
                        }
                        Process lastProcess = processes.get(processes.size() - 1);
                        jobsList.add(new BackgroundJob(jobNo, lastProcess.pid(), jobCommand, lastProcess));
                        System.out.println("[" + jobNo + "] " + lastProcess.pid());
                    } else {
                        Process lastProcess = processes.get(processes.size() - 1);
                        lastProcess.waitFor();
                    }
                } catch (Exception e) {
                    System.err.println("Error executing pipeline: " + e.getMessage());
                }
                continue;
            }

            // Parse Redirection Operators
            String redirectFile = null;
            boolean appendRedirect = false;
            boolean redirectStderr = false;
            boolean redirectStdout = false;

            int redirectIndex = -1;
            for (int i = 0; i < argsList.size(); i++) {
                String arg = argsList.get(i);
                if (arg.equals(">") || arg.equals("1>")) {
                    redirectIndex = i;
                    redirectStdout = true;
                    appendRedirect = false;
                    break;
                } else if (arg.equals(">>") || arg.equals("1>>")) {
                    redirectIndex = i;
                    redirectStdout = true;
                    appendRedirect = true;
                    break;
                } else if (arg.equals("2>")) {
                    redirectIndex = i;
                    redirectStderr = true;
                    appendRedirect = false;
                    break;
                } else if (arg.equals("2>>")) {
                    redirectIndex = i;
                    redirectStderr = true;
                    appendRedirect = true;
                    break;
                }
            }

            if (redirectIndex != -1 && redirectIndex + 1 < argsList.size()) {
                redirectFile = argsList.get(redirectIndex + 1);
                argsList.remove(redirectIndex + 1);
                argsList.remove(redirectIndex);
            }

            String[] parts = argsList.toArray(new String[0]);
            String command = parts[0];

            java.io.PrintStream originalOut = System.out;
            java.io.PrintStream originalErr = System.err;
            try {
                if (redirectStdout && redirectFile != null) {
                    java.io.File file = new java.io.File(redirectFile);
                    if (!file.isAbsolute()) {
                        file = new java.io.File(currentDir, redirectFile);
                    }
                    java.io.File parent = file.getParentFile();
                    if (parent != null && !parent.exists()) {
                        parent.mkdirs();
                    }
                    java.io.PrintStream fileOut = new java.io.PrintStream(new java.io.FileOutputStream(file, appendRedirect));
                    System.setOut(fileOut);
                }
                if (redirectStderr && redirectFile != null) {
                    java.io.File file = new java.io.File(redirectFile);
                    if (!file.isAbsolute()) {
                        file = new java.io.File(currentDir, redirectFile);
                    }
                    java.io.File parent = file.getParentFile();
                    if (parent != null && !parent.exists()) {
                        parent.mkdirs();
                    }
                    java.io.PrintStream fileErr = new java.io.PrintStream(new java.io.FileOutputStream(file, appendRedirect));
                    System.setErr(fileErr);
                }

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
                            System.err.println("cd: " + (parts.length > 1 ? parts[1] : "~") + ": No such file or directory");
                        }
                    } catch (Exception e) {
                        System.err.println("cd: " + (parts.length > 1 ? parts[1] : "~") + ": No such file or directory");
                    }
                } else if (command.equals("type")) {
                    if (parts.length < 2) {
                        System.err.println("type: missing operand");
                    } else {
                        String arg = parts[1];
                        java.util.List<String> builtins = java.util.Arrays.asList("echo", "exit", "type", "pwd", "cd", "jobs");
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
                } else if (command.equals("jobs")) {
                    reapJobs(true);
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

                            if (redirectStdout && redirectFile != null) {
                                java.io.File file = new java.io.File(redirectFile);
                                if (!file.isAbsolute()) {
                                    file = new java.io.File(currentDir, redirectFile);
                                }
                                java.io.File parent = file.getParentFile();
                                if (parent != null && !parent.exists()) {
                                    parent.mkdirs();
                                }
                                if (appendRedirect) {
                                    pb.redirectOutput(ProcessBuilder.Redirect.appendTo(file));
                                } else {
                                    pb.redirectOutput(file);
                                }
                            } else {
                                pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                            }

                            if (redirectStderr && redirectFile != null) {
                                java.io.File file = new java.io.File(redirectFile);
                                if (!file.isAbsolute()) {
                                    file = new java.io.File(currentDir, redirectFile);
                                }
                                java.io.File parent = file.getParentFile();
                                if (parent != null && !parent.exists()) {
                                    parent.mkdirs();
                                }
                                if (appendRedirect) {
                                    pb.redirectError(ProcessBuilder.Redirect.appendTo(file));
                                } else {
                                    pb.redirectError(file);
                                }
                            } else {
                                pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                            }

                            pb.redirectInput(ProcessBuilder.Redirect.INHERIT);

                            Process process = pb.start();
                            if (runInBackground) {
                                int jobNo;
                                if (jobsList.isEmpty()) {
                                    jobNo = 1;
                                } else {
                                    int maxJobNo = 0;
                                    for (BackgroundJob job : jobsList) {
                                        if (job.jobNo > maxJobNo) {
                                            maxJobNo = job.jobNo;
                                        }
                                    }
                                    jobNo = maxJobNo + 1;
                                }
                                String jobCommand = input.trim();
                                if (jobCommand.endsWith("&")) {
                                    jobCommand = jobCommand.substring(0, jobCommand.length() - 1).trim();
                                }
                                jobsList.add(new BackgroundJob(jobNo, process.pid(), jobCommand, process));
                                System.out.println("[" + jobNo + "] " + process.pid());
                            } else {
                                process.waitFor();
                            }
                        } catch (Exception e) {
                            System.err.println(command + ": command not found");
                        }
                    } else {
                        System.err.println(command + ": command not found");
                    }
                }
            } finally {
                if (System.out != originalOut) {
                    System.out.close();
                    System.setOut(originalOut);
                }
                if (System.err != originalErr) {
                    System.err.close();
                    System.setErr(originalErr);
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
        if (command.contains("/") || (System.getProperty("os.name").toLowerCase().contains("win") && command.contains("\\"))) {
            java.io.File file = new java.io.File(command);
            if (file.exists() && file.isFile() && file.canExecute()) {
                return file.getAbsolutePath();
            }
            return null;
        }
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

    private static boolean isBuiltin(String command) {
        return java.util.Arrays.asList("echo", "exit", "type", "pwd", "cd", "jobs").contains(command);
    }

    private static void executeSubshellCommand(String[] parts) {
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
            try {
                System.out.println(new java.io.File(".").getCanonicalPath());
            } catch (Exception e) {
                System.out.println(System.getProperty("user.dir"));
            }
        } else if (command.equals("cd")) {
            // cd has no output, does nothing in subshell
        } else if (command.equals("type")) {
            if (parts.length < 2) {
                System.err.println("type: missing operand");
            } else {
                String arg = parts[1];
                java.util.List<String> builtins = java.util.Arrays.asList("echo", "exit", "type", "pwd", "cd", "jobs");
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
        } else if (command.equals("jobs")) {
            // jobs in subshell
        } else {
            String path = getPath(command);
            if (path != null) {
                try {
                    java.util.List<String> commandList = java.util.Arrays.asList(parts);
                    ProcessBuilder pb = new ProcessBuilder(commandList);
                    pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                    pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                    Process process = pb.start();
                    process.waitFor();
                } catch (Exception e) {
                    System.err.println(command + ": command not found");
                }
            } else {
                System.err.println(command + ": command not found");
            }
        }
    }
}
