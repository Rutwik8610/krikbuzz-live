package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.CommentaryEntry;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Spring Data MongoDB repository for {@link CommentaryEntry} documents.
 */
public interface CommentaryRepository extends MongoRepository<CommentaryEntry, String> {

	boolean existsByDeliveryId(String deliveryId);

	Optional<CommentaryEntry> findByDeliveryId(String deliveryId);

	List<CommentaryEntry> findByMatchIdOrderBySequenceNumberAsc(String matchId);
}
