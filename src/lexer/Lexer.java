package lexer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

//The lexer reads the users input, and breaks it into tokens
//for example; if the user entered "CREATE DATABASE school;" the lexer would make it "CREATE   DATABASE   IDENTIFIER(\"school\")   SEMICOLON"
//So its just recoignizing the pieces of a query, but not validating it or anything else. The parser will do that.
public class Lexer {
    //Stores the complete command text that the lexer needs to scan
    private final String input;
    //Stores the current character position while scanning the input string
    private int position;

    //Saves the input text and starts the scan at the first character
    public Lexer(String input) {
        if (input == null) {
            throw new IllegalArgumentException("Lexer input cannot be null");
        }
        this.input = input;
        this.position = 0;
    }

    //Scans the input string from left to right and returns a list of token objects
    public List<Token> tokenize() {
        //Creates a list to store each token as it is recognized
        List<Token> tokens = new ArrayList<>();

        //Keeps scanning until the position reaches the end of the input
        while (position < input.length()) {
            char current = input.charAt(position);

            if (Character.isWhitespace(current)) {
                //Whitespace separates parts of a command, so it is skipped
                position++;
            } else if (isLetter(current)) {
                //A word can be a keyword or an identifier, so read the whole word first
                tokens.add(readWord());
            } else if (Character.isDigit(current)
                    || (current == '-' && hasNextDigit())) {
                //Numbers can be integers or decimals; a minus sign is included when followed by a digit
                tokens.add(readNumber());
            } else if (current == '"') {
                //A double quote starts a string value
                tokens.add(readString());
            } else {
                //Anything else should be punctuation or an operator
                tokens.add(readSymbol());
            }
        }

        //Adds a final token so the parser can recognize that there is no more input
        tokens.add(new Token(TokenType.END_OF_INPUT, ""));
        return tokens;
    }

    //Reads letters and digits together as one word, then checks if it is a keyword
    private Token readWord() {
        int start = position;
        position++;
        while (position < input.length() && isIdentifierPart(input.charAt(position))) {
            position++;
        }

        String text = input.substring(start, position);
        return new Token(keywordType(text), text);
    }

    //Converts known command words into their keyword token types; other words are identifiers
    private TokenType keywordType(String word) {
        //Uppercase comparison makes keywords work regardless of how they are capitalized
        String upper = word.toUpperCase(Locale.ROOT);
        switch (upper) {
            case "CREATE": return TokenType.CREATE;
            case "DATABASE": return TokenType.DATABASE;
            case "TABLE": return TokenType.TABLE;
            case "PRIMARY": return TokenType.PRIMARY;
            case "USE": return TokenType.USE;
            case "DESCRIBE": return TokenType.DESCRIBE;
            case "ALL": return TokenType.ALL;
            case "RENAME": return TokenType.RENAME;
            case "INSERT": return TokenType.INSERT;
            case "VALUES": return TokenType.VALUES;
            case "UPDATE": return TokenType.UPDATE;
            case "SET": return TokenType.SET;
            case "SELECT": return TokenType.SELECT;
            case "FROM": return TokenType.FROM;
            case "WHERE": return TokenType.WHERE;
            case "LET": return TokenType.LET;
            case "KEY": return TokenType.KEY;
            case "DELETE": return TokenType.DELETE;
            case "INPUT": return TokenType.INPUT;
            case "OUTPUT": return TokenType.OUTPUT;
            case "EXIT": return TokenType.EXIT;
            case "AND": return TokenType.AND;
            case "OR": return TokenType.OR;
            case "INTEGER": return TokenType.INTEGER_TYPE;
            case "FLOAT": return TokenType.FLOAT_TYPE;
            case "TEXT": return TokenType.TEXT_TYPE;
            case "COUNT": return TokenType.COUNT;
            case "MIN": return TokenType.MIN;
            case "MAX": return TokenType.MAX;
            case "AVERAGE": return TokenType.AVERAGE;
            default: return TokenType.IDENTIFIER;
        }
    }

    //Reads the digits of an integer or decimal and labels it with the right token type
    private Token readNumber() {
        int start = position;
        //Includes the minus sign as part of a negative number
        if (input.charAt(position) == '-') {
            position++;
        }
        while (position < input.length() && Character.isDigit(input.charAt(position))) {
            position++;
        }

        boolean isFloat = false;
        if (position < input.length() && input.charAt(position) == '.') {
            isFloat = true;
            position++;
            //A decimal point must be followed by at least one digit
            int fractionalStart = position;
            while (position < input.length() && Character.isDigit(input.charAt(position))) {
                position++;
            }
            if (fractionalStart == position) {
                throw error("Expected a digit after the decimal point");
            }
        }

        String text = input.substring(start, position);
        return new Token(isFloat ? TokenType.FLOAT : TokenType.INTEGER, text);
    }

    //Reads characters between double quotes and stores them as one string token
    private Token readString() {
        int start = position;
        position++; // opening quote
        int contentStart = position;

        while (position < input.length() && input.charAt(position) != '"') {
            position++;
        }
        //If no closing quote is found, the string is incomplete
        if (position == input.length()) {
            throw error("Unterminated string literal");
        }

        String text = input.substring(contentStart, position);
        position++; // closing quote
        return new Token(TokenType.STRING, text);
    }

    //Reads one punctuation mark or operator and returns the matching token
    private Token readSymbol() {
        char current = input.charAt(position);
        switch (current) {
            case '(': position++; return new Token(TokenType.LEFT_PAREN, "(");
            case ')': position++; return new Token(TokenType.RIGHT_PAREN, ")");
            case ',': position++; return new Token(TokenType.COMMA, ",");
            case ';': position++; return new Token(TokenType.SEMICOLON, ";");
            case '*': position++; return new Token(TokenType.STAR, "*");
            case '=': position++; return new Token(TokenType.EQUALS, "=");
            case '!':
                //The exclamation mark is valid only as part of !=
                if (peek('=')) {
                    position += 2;
                    return new Token(TokenType.NOT_EQUALS, "!=");
                }
                throw error("Expected '=' after '!'");
            case '<':
                //Check two-character operators before treating < as a single-character operator
                if (peek('=')) {
                    position += 2;
                    return new Token(TokenType.LESS_THAN_OR_EQUAL, "<=");
                }
                position++;
                return new Token(TokenType.LESS_THAN, "<");
            case '>':
                //Check for >= before treating > as a single-character operator
                if (peek('=')) {
                    position += 2;
                    return new Token(TokenType.GREATER_THAN_OR_EQUAL, ">=");
                }
                position++;
                return new Token(TokenType.GREATER_THAN, ">");
            default:
                throw error("Unexpected character '" + current + "'");
        }
    }

    //Checks whether the next character matches the expected character
    private boolean peek(char expected) {
        return position + 1 < input.length() && input.charAt(position + 1) == expected;
    }

    //Checks whether a minus sign is immediately followed by a digit
    private boolean hasNextDigit() {
        return position + 1 < input.length() && Character.isDigit(input.charAt(position + 1));
    }

    //Identifiers start with a letter
    private boolean isLetter(char value) {
        return (value >= 'A' && value <= 'Z') || (value >= 'a' && value <= 'z');
    }

    //The rest of an identifier can contain letters or digits
    private boolean isLetterOrDigit(char value) {
        return isLetter(value) || Character.isDigit(value);
    }

    //INPUT filenames like project-test-data.txt need dashes/dots/path separators in the word
    //92 is a backslash - wrote it as a number so the source file stays simpler
    private boolean isIdentifierPart(char value) {
        if (isLetterOrDigit(value)) {
            return true;
        }
        if (value == '_' || value == '-' || value == '.' || value == '/') {
            return true;
        }
        return value == 92;
    }

    //Builds an error message that tells where the lexer stopped
    private IllegalArgumentException error(String message) {
        return new IllegalArgumentException(message + " at position " + position);
    }
}
