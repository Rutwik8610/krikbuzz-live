package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Spring Data MongoDB repository for {@link Match} documents.
 */
public interface MatchRepository extends MongoRepository<Match, String> {

	/**
	 * Finds all matches currently in the given {@link MatchStatus}.
	 *
	 * @param status match lifecycle status
	 * @return matching matches
	 */
	List<Match> findByStatus(MatchStatus status);

	/**
	 * Finds all matches in the given {@link MatchStatus}, ordered newest first.
	 *
	 * @param status match lifecycle status
	 * @return matching matches ordered by {@code createdAt} descending
	 */
	List<Match> findByStatusOrderByCreatedAtDesc(MatchStatus status);

	/**
	 * Counts matches currently in the given {@link MatchStatus}.
	 *
	 * @param status match lifecycle status
	 * @return match count
	 */
	long countByStatus(MatchStatus status);
}
