package parser.commands;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

//Represents CREATE TABLE and stores each column's declared information
public final class CreateTable implements Command {
    public static final class AttributeDefinition {
        public final String name;
        public final String dataType;
        public final boolean primaryKey;

        public AttributeDefinition(String name, String dataType, boolean primaryKey) {
            this.name = name;
            this.dataType = dataType;
            this.primaryKey = primaryKey;
        }
    }

    public final String name;
    public final List<AttributeDefinition> attributes;

    public CreateTable(String name, List<AttributeDefinition> attributes) {
        this.name = name;
        this.attributes = Collections.unmodifiableList(new ArrayList<>(attributes));
    }
}
