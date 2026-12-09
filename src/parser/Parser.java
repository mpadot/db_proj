package parser;

import java.util.ArrayList;
import java.util.List;

import lexer.Token;
import lexer.TokenType;
import parser.commands.Command;
import parser.commands.CreateDatabase;
import parser.commands.CreateTable;
import parser.commands.Delete;
import parser.commands.Describe;
import parser.commands.Exit;
import parser.commands.Input;
import parser.commands.Insert;
import parser.commands.Let;
import parser.commands.Rename;
import parser.commands.Select;
import parser.commands.Update;
import parser.commands.UseDatabase;

//The parser checks whether the tokens from the lexer follow the command grammar
//and builds a command object that the executor can understand.
public class Parser {
    //Stores all tokens produced by the lexer
    private final List<Token> tokens;
    //Tracks which token the parser is currently reading
    private int position;

    //Saves the token list and starts reading from its first token
    public Parser(List<Token> tokens) {
        if (tokens == null || tokens.isEmpty()) {
            throw new IllegalArgumentException("Parser needs a non-empty token list");
        }
        this.tokens = new ArrayList<>(tokens);
        this.position = 0;
        //Adds an end marker when a caller provides tokens without one
        if (this.tokens.get(this.tokens.size() - 1).getType() != TokenType.END_OF_INPUT) {
            this.tokens.add(new Token(TokenType.END_OF_INPUT, ""));
        }
    }

    //Parses one complete command, including its required semicolon
    public Command parse() {
        Command command = parseCommand();
        expect(TokenType.SEMICOLON, "Expected ';' after the command");
        expect(TokenType.END_OF_INPUT, "Unexpected token after the command");
        return command;
    }

    //Chooses a command rule by looking at the first token
    private Command parseCommand() {
        switch (current().getType()) {
            case CREATE:
                return parseCreate();
            case USE:
                advance();
                return new UseDatabase(expectIdentifier("Expected a database name after USE"));
            case DESCRIBE:
                return parseDescribe();
            case RENAME:
                return parseRename();
            case INSERT:
                return parseInsert();
            case UPDATE:
                return parseUpdate();
            case SELECT:
                return parseSelect();
            case LET:
                return parseLet();
            case DELETE:
                return parseDelete();
            case INPUT:
                return parseInput();
            case EXIT:
                advance();
                return new Exit();
            default:
                throw error("Expected a command");
        }
    }

    //CREATE can begin either a database command or a table command
    private Command parseCreate() {
        advance();
        if (match(TokenType.DATABASE)) {
            return new CreateDatabase(expectIdentifier("Expected a database name after CREATE DATABASE"));
        }
        if (match(TokenType.TABLE)) {
            return parseCreateTable();
        }
        throw error("Expected DATABASE or TABLE after CREATE");
    }

    //Reads the table name, then one or more attribute definitions in parentheses
    private CreateTable parseCreateTable() {
        String tableName = expectIdentifier("Expected a table name after CREATE TABLE");
        expect(TokenType.LEFT_PAREN, "Expected '(' before the table attributes");

        List<CreateTable.AttributeDefinition> attributes = new ArrayList<>();
        attributes.add(parseAttribute());
        while (match(TokenType.COMMA)) {
            attributes.add(parseAttribute());
        }

        expect(TokenType.RIGHT_PAREN, "Expected ')' after the table attributes");
        return new CreateTable(tableName, attributes);
    }

    //Reads one attribute name, its data type, and an optional PRIMARY KEY marker
    private CreateTable.AttributeDefinition parseAttribute() {
        String name = expectIdentifier("Expected an attribute name");
        String dataType;
        if (match(TokenType.INTEGER_TYPE)) {
            dataType = "INTEGER";
        } else if (match(TokenType.FLOAT_TYPE)) {
            dataType = "FLOAT";
        } else if (match(TokenType.TEXT_TYPE)) {
            dataType = "TEXT";
        } else {
            throw error("Expected an attribute type: INTEGER, FLOAT, or TEXT");
        }

        boolean primaryKey = false;
        if (match(TokenType.PRIMARY)) {
            expect(TokenType.KEY, "Expected KEY after PRIMARY");
            primaryKey = true;
        }
        return new CreateTable.AttributeDefinition(name, dataType, primaryKey);
    }

    //DESCRIBE accepts a table name or the special word ALL
    private Describe parseDescribe() {
        advance();
        if (match(TokenType.ALL)) {
            return new Describe(null, true);
        }
        return new Describe(expectIdentifier("Expected a table name or ALL after DESCRIBE"), false);
    }

    //RENAME reads a table name followed by the replacement attribute names
    private Rename parseRename() {
        advance();
        String tableName = expectIdentifier("Expected a table name after RENAME");
        expect(TokenType.LEFT_PAREN, "Expected '(' before the replacement names");
        List<String> names = parseIdentifierList("Expected a replacement name");
        expect(TokenType.RIGHT_PAREN, "Expected ')' after the replacement names");
        return new Rename(tableName, names);
    }

    //INSERT reads a table name and a comma-separated list of values
    private Insert parseInsert() {
        advance();
        String tableName = expectIdentifier("Expected a table name after INSERT");
        expect(TokenType.VALUES, "Expected VALUES after the table name");
        expect(TokenType.LEFT_PAREN, "Expected '(' before the inserted values");
        List<Object> values = parseValueList();
        expect(TokenType.RIGHT_PAREN, "Expected ')' after the inserted values");
        return new Insert(tableName, values);
    }

    //UPDATE reads assignments and an optional WHERE condition
    private Update parseUpdate() {
        advance();
        String tableName = expectIdentifier("Expected a table name after UPDATE");
        expect(TokenType.SET, "Expected SET after the table name");
        List<Update.Assignment> assignments = new ArrayList<>();
        assignments.add(parseAssignment());
        while (match(TokenType.COMMA)) {
            assignments.add(parseAssignment());
        }
        Condition condition = null;
        if (match(TokenType.WHERE)) {
            condition = parseCondition();
        }
        return new Update(tableName, assignments, condition);
    }

    //Reads one attribute=value pair used by UPDATE
    private Update.Assignment parseAssignment() {
        String name = expectIdentifier("Expected an attribute name in the assignment");
        expect(TokenType.EQUALS, "Expected '=' after the attribute name");
        return new Update.Assignment(name, parseValue());
    }

    //LET reads a new table name, an optional key, and then a SELECT command
    private Let parseLet() {
        advance();
        String tableName = expectIdentifier("Expected a new table name after LET");
        String keyName = null;
        if (match(TokenType.KEY)) {
            keyName = expectIdentifier("Expected a key attribute name after KEY");
        }
        Select select = parseSelect();
        return new Let(tableName, keyName, select);
    }

    //DELETE reads a table name and an optional WHERE condition
    private Delete parseDelete() {
        advance();
        String tableName = expectIdentifier("Expected a table name after DELETE");
        Condition condition = null;
        if (match(TokenType.WHERE)) {
            condition = parseCondition();
        }
        return new Delete(tableName, condition);
    }

    //INPUT reads a source filename and an optional OUTPUT filename
    private Input parseInput() {
        advance();
        String inputFile = expectFileName("Expected a filename after INPUT");
        String outputFile = null;
        if (match(TokenType.OUTPUT)) {
            outputFile = expectFileName("Expected a filename after OUTPUT");
        }
        return new Input(inputFile, outputFile);
    }

    //SELECT reads selected columns or aggregates, source tables, and an optional condition
    private Select parseSelect() {
        expect(TokenType.SELECT, "Expected SELECT");
        List<Select.SelectItem> items = new ArrayList<>();
        items.add(parseSelectItem());
        while (match(TokenType.COMMA)) {
            items.add(parseSelectItem());
        }

        expect(TokenType.FROM, "Expected FROM after the selected columns");
        List<String> tables = parseIdentifierList("Expected a table name after FROM");
        Condition condition = null;
        if (match(TokenType.WHERE)) {
            condition = parseCondition();
        }
        return new Select(items, tables, condition);
    }

    //A selected item is either an attribute or an aggregate function call
    private Select.SelectItem parseSelectItem() {
        TokenType type = current().getType();
        if (type == TokenType.COUNT || type == TokenType.MIN
                || type == TokenType.MAX || type == TokenType.AVERAGE) {
            String function = advance().getText();
            expect(TokenType.LEFT_PAREN, "Expected '(' after the aggregate name");
            String argument;
            if (match(TokenType.STAR)) {
                argument = "*";
            } else {
                argument = expectIdentifier("Expected an attribute name or * in the aggregate");
            }
            expect(TokenType.RIGHT_PAREN, "Expected ')' after the aggregate argument");
            return new Select.SelectItem(null, function, argument);
        }
        return new Select.SelectItem(
                expectIdentifier("Expected an attribute name or aggregate in SELECT"), null, null);
    }

    //Reads a comparison followed by any number of AND or OR comparison links
    private Condition parseCondition() {
        List<Condition.Comparison> comparisons = new ArrayList<>();
        List<Condition.LogicalOperator> operators = new ArrayList<>();
        comparisons.add(parseComparison());

        while (current().getType() == TokenType.AND || current().getType() == TokenType.OR) {
            TokenType logicalType = advance().getType();
            operators.add(logicalType == TokenType.AND
                    ? Condition.LogicalOperator.AND : Condition.LogicalOperator.OR);
            comparisons.add(parseComparison());
        }
        return new Condition(comparisons, operators);
    }

    //Reads attribute, comparison operator, and a value or another attribute
    private Condition.Comparison parseComparison() {
        String left = expectIdentifier("Expected an attribute name at the start of a condition");
        String operator;
        switch (current().getType()) {
            case EQUALS: operator = "="; break;
            case NOT_EQUALS: operator = "!="; break;
            case LESS_THAN: operator = "<"; break;
            case LESS_THAN_OR_EQUAL: operator = "<="; break;
            case GREATER_THAN: operator = ">"; break;
            case GREATER_THAN_OR_EQUAL: operator = ">="; break;
            default: throw error("Expected a comparison operator in the condition");
        }
        advance();

        if (isValueToken(current().getType())) {
            return new Condition.Comparison(left, operator, parseValue(), false);
        }
        return new Condition.Comparison(
                left, operator, expectIdentifier("Expected a value or attribute after the comparison operator"), true);
    }

    //Converts a literal token into the Java value that it represents
    private Object parseValue() {
        Token token = current();
        if (match(TokenType.INTEGER)) {
            try {
                return Integer.valueOf(token.getText());
            } catch (NumberFormatException exception) {
                throw error("Integer value is outside the supported range");
            }
        }
        if (match(TokenType.FLOAT)) {
            try {
                return Double.valueOf(token.getText());
            } catch (NumberFormatException exception) {
                throw error("Invalid floating-point value");
            }
        }
        if (match(TokenType.STRING)) {
            return token.getText();
        }
        throw error("Expected an integer, float, or quoted string value");
    }

    //Reads one or more comma-separated literal values
    private List<Object> parseValueList() {
        List<Object> values = new ArrayList<>();
        values.add(parseValue());
        while (match(TokenType.COMMA)) {
            values.add(parseValue());
        }
        return values;
    }

    //Reads one or more comma-separated identifiers
    private List<String> parseIdentifierList(String itemError) {
        List<String> names = new ArrayList<>();
        names.add(expectIdentifier(itemError));
        while (match(TokenType.COMMA)) {
            names.add(expectIdentifier(itemError));
        }
        return names;
    }

    //Reads either a bare identifier or a quoted string as a filename
    private String expectFileName(String message) {
        if (current().getType() == TokenType.IDENTIFIER || current().getType() == TokenType.STRING) {
            return advance().getText();
        }
        throw error(message);
    }

    //Checks whether the current token is a literal value
    private boolean isValueToken(TokenType type) {
        return type == TokenType.INTEGER || type == TokenType.FLOAT || type == TokenType.STRING;
    }

    //Reads an identifier token or reports why one was expected
    private String expectIdentifier(String message) {
        if (current().getType() != TokenType.IDENTIFIER) {
            throw error(message);
        }
        return advance().getText();
    }

    //Consumes the current token only when it has the requested type
    private boolean match(TokenType type) {
        if (current().getType() == type) {
            advance();
            return true;
        }
        return false;
    }

    //Requires and consumes a particular token type
    private Token expect(TokenType type, String message) {
        if (current().getType() != type) {
            throw error(message);
        }
        return advance();
    }

    //Moves to the next token and returns the token that was just consumed
    private Token advance() {
        Token token = current();
        if (position < tokens.size() - 1) {
            position++;
        }
        return token;
    }

    //Returns the token currently being examined, or the final end marker
    private Token current() {
        if (position >= tokens.size()) {
            return tokens.get(tokens.size() - 1);
        }
        return tokens.get(position);
    }

    //Includes the unexpected token and its text in parser error messages
    private IllegalArgumentException error(String message) {
        Token token = current();
        return new IllegalArgumentException(message + "; found " + token);
    }
}
