package parser.commands;

//Represents DESCRIBE table or DESCRIBE ALL
public final class Describe implements Command {
    public final String tableName;
    public final boolean describeAll;

    public Describe(String tableName, boolean describeAll) {
        this.tableName = tableName;
        this.describeAll = describeAll;
    }
}
