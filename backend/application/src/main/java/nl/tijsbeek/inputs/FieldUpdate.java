package nl.tijsbeek.inputs;

public record FieldUpdate<T>(boolean supplied, T value) {
}
