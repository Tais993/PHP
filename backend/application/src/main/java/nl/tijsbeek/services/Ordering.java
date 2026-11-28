package nl.tijsbeek.services;

import nl.tijsbeek.exceptions.InvalidOrderException;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;

final class Ordering {
    private Ordering() {}

    static <T> List<T> reorder(List<Long> ids, List<T> items, Function<T, Long> idOf,
                               BiConsumer<T, Integer> setPosition, String invalidOrderMessage) {
        Map<Long, T> itemsById = items.stream().collect(Collectors.toMap(idOf, Function.identity()));
        if (ids == null || ids.size() != itemsById.size() || !new HashSet<>(ids).equals(itemsById.keySet())) {
            throw new InvalidOrderException(invalidOrderMessage);
        }

        List<T> ordered = ids.stream().map(itemsById::get).toList();
        for (int position = 0; position < ordered.size(); position++) {
            setPosition.accept(ordered.get(position), position);
        }
        return ordered;
    }
}
