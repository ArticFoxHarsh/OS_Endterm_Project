# OS Endterm Project - Custom POSIX Shell in Java

[![build-status](https://img.shields.io/badge/build-passing-brightgreen)](https://github.com/ArticFoxHarsh/OS_Endterm_Project)
[![language](https://img.shields.io/badge/language-Java_25-orange)](https://oracle.com/java)

A robust, POSIX-like command-line shell implemented from scratch in Java. This shell supports standard command execution, parameter quoting/escaping, command path resolution, input/output/error redirection, background job execution with automatic process reaping, and arbitrary multi-stage piping for both external executables and shell built-ins.

---

## 🚀 Key Features

* **Command Parser**: Handles complex argument parsing including backslash escaping (`\`), single quotes (`'...'`) for literal strings, and double quotes (`"..."`) with selective escape sequences.
* **Path Resolution**: Dynamically checks system directories listed in the `PATH` environment variable to locate and execute external files, supporting both absolute and relative path executions.
* **Interactive REPL**: Standard interactive loop displaying the `$ ` prompt, reading user inputs, and printing output.
* **Built-in Commands**: Supports standard built-ins:
  * `cd` (handles target paths, absolute/relative paths, and `~` home expansions)
  * `pwd` (prints current working directory)
  * `echo` (prints arguments to standard output)
  * `type` (checks if a command is a shell built-in or locate its executable file path)
  * `exit` (safely exits the shell with status code `0`)
  * `jobs` (displays background jobs and status details)
* **Stream Redirection**:
  * Output redirection (`>` or `1>`) and appending output (`>>` or `1>>`)
  * Standard Error redirection (`2>`) and appending standard error (`2>>`)
* **Arbitrary Multi-Stage Pipelines**: Seamlessly chain multiple commands together (`cmd1 | cmd2 | cmd3 | ...`). Both external system binaries and in-shell builtins can be chained at any position in the pipeline.
* **Job Control & Process Reaping**:
  * Spawns processes in the background using the trailing `&` operator.
  * Recycles job numbers efficiently, reusing index numbers when processes exit.
  * Recalculates dynamic markers (`+` for the most recent job, `-` for the second most recent job) on the fly.
  * Implements automatic non-blocking process reaping (`waitpid` style) executed before every prompt.

---

## 🛠️ Architecture & Core Mechanics

### 1. Built-in Pipeline Execution (JVM Subshelling)
Piping input/output of external binaries is natively supported by the operating system. However, shell built-ins run in-process, meaning redirecting standard streams directly on JVM threads is unsafe. To enable built-ins to be chained at any stage of a pipeline (e.g., `ls | type exit | wc`), the shell spawns a lightweight Java child subshell via `Main --subshell <args>`. The system streams of this subshell are then piped using `ProcessBuilder.startPipeline(...)`.

### 2. Async Background Reaping
To prevent zombie processes and update job status automatically without lagging user interaction, the shell performs a non-blocking check on all active processes in `jobsList` using `process.isAlive()` immediately before presenting the next prompt. Any completed process is reported as `Done` and removed from the active job table.

---

## 💻 Getting Started

### Prerequisites
* **Java Development Kit (JDK)**: Version 21 or higher (developed and tested on JDK 25)
* **Apache Maven** (Optional, for package building)

### Compiling
To compile the shell from the source code, run:
```bash
javac -d target/classes src/main/java/Main.java
```
Or build using Maven:
```bash
mvn package
```

### Running the Shell
To run the compiled shell interactively:
```bash
java -cp target/classes Main
```

---

## 📝 Example Commands

```bash
# Standard navigation and output
$ cd ~/Documents
$ pwd

# Parameter quoting & escaping
$ echo "Hello \"World\" from Antigravity Shell"

# Redirection
$ echo "Build a custom shell" > output.txt
$ cat output.txt

# Multi-stage pipelines
$ cat pom.xml | head -n 15 | wc

# Chaining built-ins in pipelines
$ ls -la | type exit | wc

# Background execution and job control
$ sleep 10 &
[1] 23948
$ jobs
[1]+  Running                 sleep 10 &
```
