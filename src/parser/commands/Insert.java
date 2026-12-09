package parser.commands;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

//Represents INSERT table VALUES (value, ...)
public final class Insert implements Command {
    public final String tableName;
    public final List<Object> values;

    public Insert(String tableName, List<Object> values) {
        this.tableName = tableName;
        this.values = Collections.unmodifiableList(new ArrayList<>(values));
    }
}
