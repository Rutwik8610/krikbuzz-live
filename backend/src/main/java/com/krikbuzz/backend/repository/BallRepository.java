package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.Ball;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Spring Data MongoDB repository for {@link Ball} delivery documents.
 */
public interface BallRepository extends MongoRepository<Ball, String> {

	/**
	 * Retrieves all deliveries for a match and innings ordered by sequence number ascending.
	 *
	 * @param matchId match identifier
	 * @param innings innings number
	 * @return ordered list of deliveries
	 */
	List<Ball> findByMatchIdAndInningsOrderBySequenceNumberAsc(String matchId, int innings);

	/**
	 * Retrieves all deliveries for a match ordered by sequence number ascending.
	 *
	 * @param matchId match identifier
	 * @return ordered list of deliveries
	 */
	List<Ball> findByMatchIdOrderBySequenceNumberAsc(String matchId);

	/**
	 * Finds the delivery with the highest sequence number for a match.
	 *
	 * @param matchId match identifier
	 * @return latest delivery if any exist
	 */
	Optional<Ball> findTopByMatchIdOrderBySequenceNumberDesc(String matchId);

	/**
	 * Retrieves all deliveries for a specific over of a match and innings ordered by sequence number.
	 */
	List<Ball> findByMatchIdAndInningsAndOverNumberOrderBySequenceNumberAsc(
			String matchId, int innings, int overNumber);

	/**
	 * Retrieves all deliveries for a match after the given sequence number, ordered ascending.
	 */
	List<Ball> findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
			String matchId, long sequenceNumber);
}
