package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.Prediction;
import com.krikbuzz.backend.model.PredictionCategory;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Spring Data MongoDB repository for {@link Prediction} documents.
 */
public interface PredictionRepository extends MongoRepository<Prediction, String> {

	boolean existsByMatchIdAndUserIdAndCategoryAndTargetInningsAndTargetOverNumberAndTargetSequenceNumber(
			String matchId,
			String userId,
			PredictionCategory category,
			Integer targetInnings,
			Integer targetOverNumber,
			Long targetSequenceNumber);

	List<Prediction> findByMatchIdAndUserIdOrderByCreatedAtDesc(String matchId, String userId);

	List<Prediction> findByMatchIdAndUserIdOrderByCreatedAtAsc(String matchId, String userId);

	List<Prediction> findByMatchIdAndEvaluatedFalse(String matchId);

	List<Prediction> findByMatchIdAndEvaluatedFalseAndTargetSequenceNumber(
			String matchId, Long targetSequenceNumber);

	List<Prediction> findByMatchIdAndEvaluatedFalseAndTargetInningsAndTargetOverNumber(
			String matchId, Integer targetInnings, Integer targetOverNumber);

	List<Prediction> findByMatchIdAndEvaluatedFalseAndTargetInnings(
			String matchId, Integer targetInnings);

	List<Prediction> findByMatchId(String matchId);

	List<Prediction> findByUserIdOrderByCreatedAtDesc(String userId);
}
