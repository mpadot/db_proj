package parser.commands;

//Represents INPUT inputFile [OUTPUT outputFile]
public final class Input implements Command {
    public final String inputFile;
    public final String outputFile;

    public Input(String inputFile, String outputFile) {
        this.inputFile = inputFile;
        this.outputFile = outputFile;
    }
}
