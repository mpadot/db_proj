import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import exec.CommandProcessor;
import exec.DbCommandProcessor;
import lexer.Lexer;
import parser.Parser;
import parser.commands.Command;
import parser.commands.Exit;
import parser.commands.Input;

//Little helper so I can make file1.output without typing every command by hand.
//It prints each statement then runs it, same idea as the interactive transcript.
public class TranscriptRunner {
    public static void main(String[] args) throws Exception {
        Path input = Paths.get(args.length > 0 ? args[0] : "project-test-data.txt");
        String text = Files.readString(input, StandardCharsets.UTF_8);
        CommandProcessor processor = new DbCommandProcessor();
        PrintStream out = System.out;
        StringBuilder statement = new StringBuilder();
        boolean insideString = false;
        //Same "collect until ; outside quotes" idea as Main
        for (int i = 0; i < text.length(); i++) {
            char current = text.charAt(i);
            statement.append(current);
            if (current == '"') {
                insideString = !insideString;
            } else if (current == ';' && !insideString) {
                String complete = statement.toString();
                statement.setLength(0);
                String trimmed = complete.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                out.println(trimmed);
                try {
                    Command command = new Parser(new Lexer(complete).tokenize()).parse();
                    if (command instanceof Exit) {
                        processor.save(out);
                        return;
                    }
                    if (command instanceof Input) {
                        out.println("Error: nested INPUT is not used in transcript mode");
                        continue;
                    }
                    processor.execute(command, out);
                } catch (RuntimeException exception) {
                    out.println("Error: " + exception.getMessage());
                }
                out.println();
            }
        }
    }
}
