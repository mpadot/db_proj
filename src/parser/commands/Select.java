package parser.commands;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import parser.Condition;

//Represents a SELECT query, including its selected items, source tables, and filter
public final class Select implements Command {
    public static final class SelectItem {
        //A normal attribute uses attributeName; an aggregate uses functionName and argument
        public final String attributeName;
        public final String functionName;
        public final String argument;

        public SelectItem(String attributeName, String functionName, String argument) {
            this.attributeName = attributeName;
            this.functionName = functionName;
            this.argument = argument;
        }

        public boolean isAggregate() {
            return functionName != null;
        }
    }

    public final List<SelectItem> items;
    public final List<String> tableNames;
    public final Condition condition;

    public Select(List<SelectItem> items, List<String> tableNames, Condition condition) {
        this.items = Collections.unmodifiableList(new ArrayList<>(items));
        this.tableNames = Collections.unmodifiableList(new ArrayList<>(tableNames));
        this.condition = condition;
    }
}
