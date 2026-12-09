package parser.commands;

//Represents LET name [KEY keyName] SELECT ...
public final class Let implements Command {
    public final String tableName;
    public final String keyName;
    public final Select select;

    public Let(String tableName, String keyName, Select select) {
        this.tableName = tableName;
        this.keyName = keyName;
        this.select = select;
    }
}
