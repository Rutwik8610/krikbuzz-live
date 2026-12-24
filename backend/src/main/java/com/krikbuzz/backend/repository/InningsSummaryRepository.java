package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.InningsSummary;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Spring Data MongoDB repository for {@link InningsSummary} documents.
 */
public interface InningsSummaryRepository extends MongoRepository<InningsSummary, String> {

	boolean existsByMatchIdAndInnings(String matchId, int innings);

	Optional<InningsSummary> findByMatchIdAndInnings(String matchId, int innings);

	List<InningsSummary> findByMatchIdOrderByInningsAsc(String matchId);
}
