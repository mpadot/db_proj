package exec;

import java.io.PrintStream;

import parser.commands.Command;

//Backend handoff: the database layer handles parsed commands and saves on EXIT
public interface CommandProcessor {
    //Executes one command and writes any messages through the provided output stream
    void execute(Command command, PrintStream output);

    //Saves database state before the program exits
    void save(PrintStream output);
}
