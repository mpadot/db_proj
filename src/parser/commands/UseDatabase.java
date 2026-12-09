package parser.commands;

//Represents USE name
public final class UseDatabase implements Command {
    public final String name;

    public UseDatabase(String name) {
        this.name = name;
    }
}
