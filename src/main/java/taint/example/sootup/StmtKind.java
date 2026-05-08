package taint.example.sootup;

public enum StmtKind {
    IDENTITY,
    ASSIGN,
    INVOKE,
    RETURN,
    RETURN_VOID,
    IF,
    GOTO,
    SWITCH,
    THROW,
    OTHER
}
