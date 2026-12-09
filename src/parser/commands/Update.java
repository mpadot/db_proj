package parser.commands;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import parser.Condition;

//Represents UPDATE table SET assignments and an optional WHERE condition
public final class Update implements Command {
    public static final class Assignment {
        public final String attributeName;
        public final Object value;

        public Assignment(String attributeName, Object value) {
            this.attributeName = attributeName;
            this.value = value;
        }
    }

    public final String tableName;
    public final List<Assignment> assignments;
    public final Condition condition;

    public Update(String tableName, List<Assignment> assignments, Condition condition) {
        this.tableName = tableName;
        this.assignments = Collections.unmodifiableList(new ArrayList<>(assignments));
        this.condition = condition;
    }
}
