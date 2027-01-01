package dev.overgrown.apoli.answer;

public enum KnownBy {
    EVERYONE,
    HOLDER,
    SERVER;

    public KnownBy or(KnownBy other) {
        return compareTo(other) >= 0 ? this : other;
    }
}
