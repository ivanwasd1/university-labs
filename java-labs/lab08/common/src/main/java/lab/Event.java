package lab;

public record Event(String type, long id, Slot slot, String text) {
    public static Event info(String text) {
        return new Event("INFO", 0, null, text);
    }

    public static Event error(String text) {
        return new Event("ERROR", 0, null, text);
    }
}
