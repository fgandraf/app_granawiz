package domain.enums

enum class DatabaseLocationError {
    EMPTY,
    INVALID_EXTENSION,
    NOT_A_DIRECTORY,
    NOT_WRITABLE,
    SAME_PATH,
    NOT_SQLITE_FILE,
    FILE_NOT_FOUND,
}
