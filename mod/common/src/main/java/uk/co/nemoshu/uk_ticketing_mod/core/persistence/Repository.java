package uk.co.nemoshu.uk_ticketing_mod.core.persistence;

import java.util.List;
import java.util.Optional;

public interface Repository<K, V> {
    Optional<V> find(K key);

    void save(K key, V value);

    List<V> findAll();
}
