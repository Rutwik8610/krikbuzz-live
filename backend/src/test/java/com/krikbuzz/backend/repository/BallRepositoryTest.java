package com.krikbuzz.backend.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.ExtraType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;

/**
 * Integration tests for {@link BallRepository} queries and per-match sequence uniqueness.
 */
@SpringBootTest
class BallRepositoryTest {

	@Autowired
	private BallRepository ballRepository;

	@Autowired
	private MongoTemplate mongoTemplate;

	private final List<String> createdBallIds = new ArrayList<>();

	@AfterEach
	void cleanUp() {
		if (!createdBallIds.isEmpty()) {
			ballRepository.deleteAllById(createdBallIds);
			createdBallIds.clear();
		}
	}

	@Test
	void findByMatchIdAndInningsReturnsOrderedDeliveriesAndLatestSequence() {
		String matchId = "match-" + UUID.randomUUID();
		String otherMatchId = "match-" + UUID.randomUUID();

		Ball inn1Ball2 = new Ball(matchId, 1, 0, 2, 2L, "Rohit", "Starc");
		inn1Ball2.setRunsScored(4);

		Ball inn1Ball1 = new Ball(matchId, 1, 0, 1, 1L, "Rohit", "Starc");
		inn1Ball1.setExtraType(ExtraType.WIDE);
		inn1Ball1.setExtras(1);

		Ball inn2Ball1 = new Ball(matchId, 2, 0, 1, 3L, "Head", "Bumrah");
		inn2Ball1.setWicket(true);
		inn2Ball1.setWicketType("BOWLED");

		Ball otherMatchBall = new Ball(otherMatchId, 1, 0, 1, 10L, "Root", "Bumrah");

		createdBallIds.add(ballRepository.save(inn1Ball2).getId());
		createdBallIds.add(ballRepository.save(inn1Ball1).getId());
		createdBallIds.add(ballRepository.save(inn2Ball1).getId());
		createdBallIds.add(ballRepository.save(otherMatchBall).getId());

		List<Ball> inningsOne = ballRepository.findByMatchIdAndInningsOrderBySequenceNumberAsc(matchId, 1);
		assertEquals(2, inningsOne.size());
		assertEquals(1L, inningsOne.get(0).getSequenceNumber());
		assertEquals(2L, inningsOne.get(1).getSequenceNumber());

		Optional<Ball> latest = ballRepository.findTopByMatchIdOrderBySequenceNumberDesc(matchId);
		assertTrue(latest.isPresent());
		assertEquals(3L, latest.get().getSequenceNumber());
		assertTrue(ballRepository.findTopByMatchIdOrderBySequenceNumberDesc("missing-" + matchId).isEmpty());
	}

	@Test
	void duplicateSequenceNumberWithinSameMatchIsRejectedByUniqueIndex() {
		mongoTemplate.indexOps(Ball.class).createIndex(
				new Index()
						.on("matchId", Sort.Direction.ASC)
						.on("sequenceNumber", Sort.Direction.ASC)
						.unique()
						.named("match_sequence_unique_idx"));

		String matchA = "match-" + UUID.randomUUID();
		String matchB = "match-" + UUID.randomUUID();

		createdBallIds.add(ballRepository.save(new Ball(matchA, 1, 0, 1, 1L, "Kohli", "Cummins")).getId());
		createdBallIds.add(ballRepository.save(new Ball(matchB, 1, 0, 1, 1L, "Smith", "Siraj")).getId());

		Ball duplicateInMatchA = new Ball(matchA, 1, 0, 2, 1L, "Gill", "Cummins");
		assertThrows(DuplicateKeyException.class, () -> ballRepository.save(duplicateInMatchA));
	}
}
