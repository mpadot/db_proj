package parser.commands;

//Represents CREATE DATABASE name
public final class CreateDatabase implements Command {
    public final String name;

    public CreateDatabase(String name) {
        this.name = name;
    }
}
