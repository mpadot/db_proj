import java.io.BufferedReader;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ServiceLoader;

import exec.CommandProcessor;
import lexer.Lexer;
import parser.Parser;
import parser.commands.Command;
import parser.commands.Exit;
import parser.commands.Input;

//Reads complete statements, sends them through the lexer and parser, then hands them to the backend
public class Main {
    //Finds the database backend registered by the project before starting the interactive loop
    public static void main(String[] args) {
        CommandProcessor processor = findCommandProcessor();
        if (processor == null) {
            System.err.println("No database command processor is registered. "
                    + "Add a ServiceLoader provider for exec.CommandProcessor.");
            return;
        }
        run(new java.io.InputStreamReader(System.in, StandardCharsets.UTF_8), System.out, processor);
    }

    //Reads statements from any Reader and routes all command output through the supplied stream
    public static void run(Reader input, PrintStream output, CommandProcessor processor) {
        if (input == null || output == null || processor == null) {
            throw new IllegalArgumentException("Input, output, and command processor are required");
        }
        processReader(input, output, processor);
    }

    //Looks for the backend implementation without coupling the front end to its storage classes
    private static CommandProcessor findCommandProcessor() {
        for (CommandProcessor processor : ServiceLoader.load(CommandProcessor.class)) {
            return processor;
        }
        return null;
    }

    //Accumulates lines until semicolons outside strings, then processes each complete statement
    private static boolean processReader(Reader input, PrintStream output,
            CommandProcessor processor) {
        try (BufferedReader reader = new BufferedReader(input)) {
            StringBuilder statement = new StringBuilder();
            boolean insideString = false;
            String line;

            while ((line = reader.readLine()) != null) {
                for (int i = 0; i < line.length(); i++) {
                    char current = line.charAt(i);
                    statement.append(current);
                    if (current == '"') {
                        insideString = !insideString;
                    } else if (current == ';' && !insideString) {
                        String completeStatement = statement.toString();
                        statement.setLength(0);
                        if (!processStatement(completeStatement, output, processor)) {
                            return false;
                        }
                    }
                }
                statement.append('\n');
            }

            if (statement.toString().trim().length() > 0) {
                output.println("Error: command ended before its required ';'");
            }
            return true;
        } catch (IOException exception) {
            output.println("Error reading command input: " + exception.getMessage());
            return true;
        }
    }

    //Lexes and parses one statement, then handles INPUT and EXIT in the front-end loop
    private static boolean processStatement(String statement, PrintStream output,
            CommandProcessor processor) {
        try {
            Command command = new Parser(new Lexer(statement).tokenize()).parse();
            if (command instanceof Exit) {
                processor.save(output);
                return false;
            }
            if (command instanceof Input) {
                return processInput((Input) command, output, processor);
            }
            processor.execute(command, output);
        } catch (RuntimeException exception) {
            output.println("Error: " + exception.getMessage());
        }
        return true;
    }

    //Runs an input script and optionally redirects that script's output to a file
    private static boolean processInput(Input command, PrintStream inheritedOutput,
            CommandProcessor processor) {
        PrintStream scriptOutput = inheritedOutput;
        boolean closeOutput = false;
        try {
            if (command.outputFile != null) {
                scriptOutput = new PrintStream(new FileOutputStream(command.outputFile), true, "UTF-8");
                closeOutput = true;
            }
            try (Reader script = Files.newBufferedReader(Paths.get(command.inputFile), StandardCharsets.UTF_8)) {
                return processReader(script, scriptOutput, processor);
            }
        } catch (IOException exception) {
            inheritedOutput.println("Error processing INPUT file: " + exception.getMessage());
            return true;
        } finally {
            if (closeOutput) {
                scriptOutput.close();
            }
        }
    }

}
