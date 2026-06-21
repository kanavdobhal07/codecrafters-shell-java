import java.util.*;
import java.io.File;
import java.io.InputStream;
import java.io.PrintStream;

public class Main {

    static class Job {
        int number;
        long pid;
        String command;
        Process process;

        Job(int number, long pid, String command, Process process) {
            this.number = number;
            this.pid = pid;
            this.command = command;
            this.process = process;
        }
    }

    static int nextJobNumber(List<Job> jobList) {
        if (jobList.isEmpty())
            return 1;
        int max = 0;
        for (Job job : jobList) {
            if (job.number > max)
                max = job.number;
        }
        return max + 1;
    }

    static void reapJobs(List<Job> jobList) {
        List<Job> done = new ArrayList<>();
        for (Job job : jobList) {
            if (!job.process.isAlive())
                done.add(job);
        }
        List<Job> running = new ArrayList<>(jobList);
        running.removeAll(done);
        List<Job> toDisplay = new ArrayList<>();
        toDisplay.addAll(running);
        toDisplay.addAll(done);
        toDisplay.sort((a, b) -> a.number - b.number);
        for (int i = 0; i < toDisplay.size(); i++) {
            Job job = toDisplay.get(i);
            if (!job.process.isAlive()) {
                char marker;
                if (i == toDisplay.size() - 1)
                    marker = '+';
                else if (i == toDisplay.size() - 2)
                    marker = '-';
                else
                    marker = ' ';
                System.out
                        .println("[" + job.number + "]" + marker + "  " + String.format("%-24s", "Done") + job.command);
            }
        }
        jobList.removeAll(done);
    }

    static List<String> parseArgs(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int i = 0;
        while (i < input.length()) {
            char c = input.charAt(i);
            if (c == '\'') {
                i++;
                while (i < input.length() && input.charAt(i) != '\'') {
                    current.append(input.charAt(i));
                    i++;
                }
                i++;
            } else if (c == '"') {
                i++;
                while (i < input.length() && input.charAt(i) != '"') {
                    if (input.charAt(i) == '\\') {
                        i++;
                        char next = input.charAt(i);
                        if (next == '"' || next == '\\') {
                            current.append(next);
                        } else {
                            current.append('\\');
                            current.append(next);
                        }
                        i++;
                    } else {
                        current.append(input.charAt(i));
                        i++;
                    }
                }
                i++;
            } else if (c == '\\') {
                i++;
                if (i < input.length()) {
                    current.append(input.charAt(i));
                    i++;
                }
            } else if (c == ' ' || c == '\t') {
                if (current.length() > 0) {
                    args.add(current.toString());
                    current.setLength(0);
                }
                i++;
            } else {
                current.append(c);
                i++;
            }
        }
        if (current.length() > 0)
            args.add(current.toString());
        return args;
    }

    static class Redirection {
        String outputFile = null;
        String errorFile = null;
        String appendOutputFile = null;
        String appendErrorFile = null;
    }

    static Redirection parseRedirection(List<String> parts) {
        Redirection redir = new Redirection();
        for (int i = 0; i < parts.size(); i++) {
            String p = parts.get(i);
            if (p.equals(">") || p.equals("1>")) {
                redir.outputFile = parts.get(i + 1);
                parts.remove(i + 1);
                parts.remove(i);
                i--;
            } else if (p.equals("2>")) {
                redir.errorFile = parts.get(i + 1);
                parts.remove(i + 1);
                parts.remove(i);
                i--;
            } else if (p.equals(">>") || p.equals("1>>")) {
                redir.appendOutputFile = parts.get(i + 1);
                parts.remove(i + 1);
                parts.remove(i);
                i--;
            } else if (p.equals("2>>")) {
                redir.appendErrorFile = parts.get(i + 1);
                parts.remove(i + 1);
                parts.remove(i);
                i--;
            }
        }
        return redir;
    }

    static void writeOrPrint(String output, Redirection redir) throws Exception {
        if (redir.outputFile != null) {
            java.io.PrintWriter pw = new java.io.PrintWriter(new java.io.FileWriter(redir.outputFile, false));
            pw.println(output);
            pw.close();
        } else if (redir.appendOutputFile != null) {
            java.io.PrintWriter pw = new java.io.PrintWriter(new java.io.FileWriter(redir.appendOutputFile, true));
            pw.println(output);
            pw.close();
        } else {
            System.out.println(output);
        }
    }

    static void touchErrorFile(Redirection redir) throws Exception {
        if (redir.errorFile != null) {
            new java.io.FileWriter(redir.errorFile, false).close();
        } else if (redir.appendErrorFile != null) {
            new java.io.FileWriter(redir.appendErrorFile, true).close();
        }
    }

    static List<List<String>> splitOnPipe(List<String> parts) {
        List<List<String>> segments = new ArrayList<>();
        List<String> current = new ArrayList<>();
        for (String p : parts) {
            if (p.equals("|")) {
                if (!current.isEmpty()) {
                    segments.add(current);
                    current = new ArrayList<>();
                }
            } else {
                current.add(p);
            }
        }
        if (!current.isEmpty())
            segments.add(current);
        return segments;
    }

    static String findExecutable(String command, String[] paths) {
        for (String p : paths) {
            File file = new File(p, command);
            if (file.exists() && file.canExecute())
                return file.getAbsolutePath();
        }
        return null;
    }

    static Set<String> BUILTINS = new HashSet<>(Arrays.asList("echo", "type", "pwd", "cd", "exit", "jobs"));

    // ADDED: run a single builtin, reading from in, writing to out
    static void runBuiltin(List<String> parts, InputStream in, PrintStream out, String[] paths, String currentDir)
            throws Exception {
        String command = parts.get(0);
        if (command.equals("echo")) {
            out.println(String.join(" ", parts.subList(1, parts.size())));
        } else if (command.equals("pwd")) {
            out.println(currentDir);
        } else if (command.equals("type")) {
            String rem = parts.get(1);
            if (BUILTINS.contains(rem)) {
                out.println(rem + " is a shell builtin");
            } else {
                String found = findExecutable(rem, paths);
                if (found != null)
                    out.println(rem + " is " + found);
                else
                    out.println(rem + ": not found");
            }
        }
        // cd/exit don't make sense mid-pipeline, ignore them
    }

    static void runPipeline(List<List<String>> segments, String[] paths, String currentDir) throws Exception {
        int n = segments.size();

        boolean[] isBuiltin = new boolean[n];
        boolean anyBuiltin = false;
        for (int i = 0; i < n; i++) {
            isBuiltin[i] = BUILTINS.contains(segments.get(i).get(0));
            if (isBuiltin[i])
                anyBuiltin = true;
        }

        // fast path: all external — use startPipeline for real OS-level pipes
        if (!anyBuiltin) {
            List<ProcessBuilder> builders = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                List<String> seg = new ArrayList<>(segments.get(i));
                Redirection redir = parseRedirection(seg);
                ProcessBuilder pb = new ProcessBuilder(seg);
                if (i == 0)
                    pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                if (i == n - 1) {
                    if (redir.outputFile != null)
                        pb.redirectOutput(new File(redir.outputFile));
                    else if (redir.appendOutputFile != null)
                        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(new File(redir.appendOutputFile)));
                    else
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                }
                pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                builders.add(pb);
            }
            List<Process> processes = ProcessBuilder.startPipeline(builders);
            for (Process p : processes)
                p.waitFor();
            return;
        }

        // slow path: at least one builtin — use thread-based piping
        InputStream currentInput = null;
        List<Thread> threads = new ArrayList<>();
        List<Process> processes = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            List<String> seg = new ArrayList<>(segments.get(i));
            parseRedirection(seg);
            boolean isLast = (i == n - 1);
            final InputStream segInput = currentInput;

            if (isBuiltin[i]) {
                if (isLast) {
                    Thread t = new Thread(() -> {
                        try {
                            runBuiltin(seg, segInput == null ? System.in : segInput, System.out, paths, currentDir);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    });
                    t.start();
                    threads.add(t);
                    currentInput = null;
                } else {
                    java.io.PipedOutputStream pout = new java.io.PipedOutputStream();
                    java.io.PipedInputStream pin = new java.io.PipedInputStream(pout);
                    PrintStream ps = new PrintStream(pout, true);
                    Thread t = new Thread(() -> {
                        try {
                            runBuiltin(seg, segInput == null ? System.in : segInput, ps, paths, currentDir);
                            ps.close();
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    });
                    t.start();
                    threads.add(t);
                    currentInput = pin;
                }
            } else {
                ProcessBuilder pb = new ProcessBuilder(seg);
                pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                if (segInput == null) {
                    pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                } else {
                    pb.redirectInput(ProcessBuilder.Redirect.PIPE);
                }
                if (isLast) {
                    pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                } else {
                    pb.redirectOutput(ProcessBuilder.Redirect.PIPE);
                }
                Process proc = pb.start();
                processes.add(proc);
                if (segInput != null) {
                    final InputStream fin = segInput;
                    final java.io.OutputStream procIn = proc.getOutputStream();
                    Thread feeder = new Thread(() -> {
                        try {
                            fin.transferTo(procIn);
                            procIn.close();
                        } catch (Exception ignored) {
                        }
                    });
                    feeder.setDaemon(true);
                    feeder.start();
                }
                if (!isLast) {
                    currentInput = proc.getInputStream();
                }
            }
        }

        for (Thread t : threads)
            t.join();
        for (Process p : processes)
            p.waitFor();
    }

    public static void main(String[] args) throws Exception {
        String currentDir = System.getProperty("user.dir");
        Scanner sc = new Scanner(System.in);

        Set<String> builtin = new HashSet<>(BUILTINS);

        String path = System.getenv("PATH");
        String[] paths = path.split(":");

        List<Job> jobList = new ArrayList<>();

        while (true) {
            reapJobs(jobList);
            System.out.print("$ ");
            System.out.flush();
            String input = sc.nextLine();

            List<String> parts = parseArgs(input);
            if (parts.isEmpty())
                continue;

            boolean background = false;
            if (!parts.isEmpty() && parts.get(parts.size() - 1).equals("&")) {
                background = true;
                parts.remove(parts.size() - 1);
            }

            List<List<String>> segments = splitOnPipe(parts);
            if (segments.size() > 1) {
                runPipeline(segments, paths, currentDir);
                continue;
            }

            Redirection redir = parseRedirection(parts);
            String command = parts.get(0);

            if (command.equals("exit")) {
                break;
            } else if (command.equals("echo")) {
                String output = String.join(" ", parts.subList(1, parts.size()));
                writeOrPrint(output, redir);
                touchErrorFile(redir);
            } else if (command.equals("jobs")) {
                List<Job> done = new ArrayList<>();
                for (Job job : jobList) {
                    if (!job.process.isAlive())
                        done.add(job);
                }
                List<Job> running = new ArrayList<>(jobList);
                running.removeAll(done);
                List<Job> toDisplay = new ArrayList<>();
                toDisplay.addAll(running);
                toDisplay.addAll(done);
                toDisplay.sort((a, b) -> a.number - b.number);
                for (int i = 0; i < toDisplay.size(); i++) {
                    Job job = toDisplay.get(i);
                    boolean isDone = !job.process.isAlive();
                    char marker;
                    if (i == toDisplay.size() - 1)
                        marker = '+';
                    else if (i == toDisplay.size() - 2)
                        marker = '-';
                    else
                        marker = ' ';
                    if (isDone) {
                        System.out.println(
                                "[" + job.number + "]" + marker + "  " + String.format("%-24s", "Done") + job.command);
                    } else {
                        System.out.println("[" + job.number + "]" + marker + "  " + String.format("%-24s", "Running")
                                + job.command + " &");
                    }
                }
                jobList.removeAll(done);
            } else if (command.equals("type")) {
                String rem = parts.get(1);
                String output;
                if (builtin.contains(rem)) {
                    output = rem + " is a shell builtin";
                } else {
                    output = rem + ": not found";
                    for (String p : paths) {
                        File file = new File(p, rem);
                        if (file.exists() && file.canExecute()) {
                            output = rem + " is " + file.getAbsolutePath();
                            break;
                        }
                    }
                }
                writeOrPrint(output, redir);
                touchErrorFile(redir);
            } else if (command.equals("pwd")) {
                writeOrPrint(currentDir, redir);
                touchErrorFile(redir);
            } else if (command.equals("cd")) {
                String target = parts.get(1);
                File dir;
                if (target.equals("~")) {
                    dir = new File(System.getenv("HOME"));
                } else if (target.startsWith("/")) {
                    dir = new File(target);
                } else {
                    dir = new File(currentDir, target);
                }
                if (dir.exists() && dir.isDirectory()) {
                    currentDir = dir.getCanonicalPath();
                } else {
                    System.out.println("cd: " + target + ": No such file or directory");
                }
            } else {
                String executablePath = findExecutable(command, paths);
                if (executablePath != null) {
                    ProcessBuilder pb = new ProcessBuilder(parts);
                    if (redir.outputFile != null) {
                        pb.redirectOutput(new File(redir.outputFile));
                    } else if (redir.appendOutputFile != null) {
                        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(new File(redir.appendOutputFile)));
                    } else {
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }
                    if (redir.errorFile != null) {
                        pb.redirectError(new File(redir.errorFile));
                    } else if (redir.appendErrorFile != null) {
                        pb.redirectError(ProcessBuilder.Redirect.appendTo(new File(redir.appendErrorFile)));
                    } else {
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                    }
                    Process proc = pb.start();
                    if (background) {
                        int jobNumber = nextJobNumber(jobList);
                        long pid = proc.pid();
                        jobList.add(new Job(jobNumber, pid, String.join(" ", parts), proc));
                        System.out.println("[" + jobNumber + "] " + pid);
                    } else {
                        proc.waitFor();
                    }
                } else {
                    System.out.println(command + ": command not found");
                }
            }
        }

        sc.close();
    }
}
