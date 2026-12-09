package parser.commands;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

//Represents RENAME table (newAttributeNames...)
public final class Rename implements Command {
    public final String tableName;
    public final List<String> attributeNames;

    public Rename(String tableName, List<String> attributeNames) {
        this.tableName = tableName;
        this.attributeNames = Collections.unmodifiableList(new ArrayList<>(attributeNames));
    }
}
