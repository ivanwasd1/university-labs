package lab;

import java.util.List;

public record Request(Command type, String user, List<Slot> slots, int minutes, long id) {
    public enum Command { LOGIN, SYNC, USERS, REQUEST_MEETING, CONFIRM, DECLINE, LIST }

    public static Request login(String user, List<Slot> slots) {
        return new Request(Command.LOGIN, user, slots, 0, 0);
    }

    public static Request sync(List<Slot> slots) {
        return new Request(Command.SYNC, null, slots, 0, 0);
    }

    public static Request invite(String user, int minutes) {
        return new Request(Command.REQUEST_MEETING, user, null, minutes, 0);
    }

    public static Request command(Command type, long id) {
        return new Request(type, null, null, 0, id);
    }
}
