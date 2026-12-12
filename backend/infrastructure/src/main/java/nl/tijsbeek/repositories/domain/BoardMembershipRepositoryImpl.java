package nl.tijsbeek.repositories.domain;

import jakarta.persistence.EntityManager;
import nl.tijsbeek.entities.BoardMembership;
import nl.tijsbeek.entities.BoardMembershipJPA;
import nl.tijsbeek.interfaces.repositories.BoardMembershipRepository;
import nl.tijsbeek.mapper.BoardMembershipMapper;
import nl.tijsbeek.repositories.jpa.BoardMembershipJpaRepository;
import nl.tijsbeek.results.BoardCollaborator;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class BoardMembershipRepositoryImpl implements BoardMembershipRepository {

    private final BoardMembershipJpaRepository jpaRepository;
    private final EntityManager entityManager;

    public BoardMembershipRepositoryImpl(BoardMembershipJpaRepository jpaRepository,
                                         EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<BoardMembership> find(long boardId, long accountId) {
        return jpaRepository.findById(new BoardMembershipJPA.Key(boardId, accountId))
                .map(BoardMembershipMapper::toDomain);
    }

    @Override
    public List<BoardMembership> findAllByBoardId(long boardId) {
        return jpaRepository.findAllByBoardIdOrderByAccountId(boardId)
                .stream()
                .map(BoardMembershipMapper::toDomain)
                .toList();
    }

    @Override
    public List<BoardCollaborator> findCollaborators(long boardId) {
        return jpaRepository.findCollaborators(boardId);
    }

    @Override
    @Transactional
    public void add(BoardMembership membership) {
        entityManager.persist(BoardMembershipMapper.toJpa(membership));
        entityManager.flush();
    }

    @Override
    public void update(BoardMembership membership) {
        jpaRepository.save(BoardMembershipMapper.toJpa(membership));
    }

    @Override
    public void delete(long boardId, long accountId) {
        jpaRepository.deleteById(new BoardMembershipJPA.Key(boardId, accountId));
    }
}
