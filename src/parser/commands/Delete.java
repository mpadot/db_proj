package parser.commands;

import parser.Condition;

//Represents DELETE table and an optional WHERE condition
public final class Delete implements Command {
    public final String tableName;
    public final Condition condition;

    public Delete(String tableName, Condition condition) {
        this.tableName = tableName;
        this.condition = condition;
    }
}
