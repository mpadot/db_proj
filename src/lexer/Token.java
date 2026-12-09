package lexer;

//The lexer breaks the commands into pieces called tokens
//each token as 2 pieces of information: the type of token and the original text of that piece
//The parser will use this information to decide whether the command is valid.
public class Token {
    private final TokenType type;
    private final String text;

    public Token(TokenType type, String text) {
        this.type = type;
        this.text = text;
    }

    //Stores what kind of piece the 
//lexer recognized and the actual text of that piece. The parser will use this information to decide whether the command is valid.
    public TokenType getType() {
        return type;
    }

    //Stores the original characters of that piece. The parser will use this information to decide whether the command is valid.
    public String getText() {
        return text;
    }

    //Returns a string representation of the token, including its type and text.
    @Override
    public String toString() {
        return type + "('" + text + "')";
    }
}