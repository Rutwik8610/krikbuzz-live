package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.ChatMessage;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Spring Data MongoDB repository for {@link ChatMessage} documents.
 */
public interface ChatMessageRepository extends MongoRepository<ChatMessage, String> {

	/**
	 * Retrieves recent chat messages for a match ordered newest-first for bounded paging.
	 */
	List<ChatMessage> findByMatchIdOrderByCreatedAtDesc(String matchId, Pageable pageable);
}
