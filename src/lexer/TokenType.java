package lexer;

//TokenType.java lists the kinds of pieces the lexer can recognize, 
// Token.java stores one recognized piece, and Lexer.java does the splitting. 
// The lexer doesn’t decide whether the whole command is valid or run it; that’s the parser and executor’s job.

//Every possible token the lexer can recognize is listed here. 
// The lexer will return a Token object with one of these types, and the parser will decide whether the command is valid.
public enum TokenType{
    //Words
    IDENTIFIER, 
    INTEGER,
    FLOAT,
    STRING,

    //Commands
    CREATE,
    DATABASE,
    TABLE,
    PRIMARY,
    USE,
    DESCRIBE,
    ALL,
    RENAME,
    INSERT,
    VALUES,
    UPDATE,
    SET,
    SELECT,
    FROM,
    WHERE,
    LET,
    KEY,
    DELETE,
    INPUT,
    OUTPUT,
    EXIT,
    COUNT,
    MIN,
    MAX,
    AVERAGE,

    //Punctuations, and other operators
    LEFT_PAREN,
    RIGHT_PAREN,
    COMMA,
    SEMICOLON,
    STAR,
    EQUALS,
    NOT_EQUALS,
    LESS_THAN,
    LESS_THAN_OR_EQUAL,
    GREATER_THAN,
    GREATER_THAN_OR_EQUAL,

    //Conditions
    AND,
    OR,
    INTEGER_TYPE,
    FLOAT_TYPE,
    TEXT_TYPE,

    //End of input
    END_OF_INPUT
}


