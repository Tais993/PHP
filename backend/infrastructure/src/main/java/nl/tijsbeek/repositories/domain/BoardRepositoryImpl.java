package nl.tijsbeek.repositories.domain;

import nl.tijsbeek.entities.Board;
import nl.tijsbeek.entities.BoardJPA;
import nl.tijsbeek.interfaces.repositories.BoardRepository;
import nl.tijsbeek.mapper.BoardMapper;
import nl.tijsbeek.results.AccessibleBoard;
import nl.tijsbeek.repositories.jpa.BoardJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class BoardRepositoryImpl implements BoardRepository {

    private final BoardJpaRepository jpaRepository;

    public BoardRepositoryImpl(BoardJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public boolean existsById(long id) {
        return jpaRepository.existsById(id);
    }

    @Override
    public boolean lockAccessibleBoard(long boardId, long accountId) {
        return jpaRepository.lockAccessibleBoard(boardId, accountId).isPresent();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccessibleBoard> findAccessibleByAccountId(long boardId, long accountId) {
        return jpaRepository.findAccessibleByAccountId(boardId, accountId).map(BoardRepositoryImpl::toAccessibleBoard);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Board> findById(long id) {
        return jpaRepository.findById(id)
                .map(BoardMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Board> findAll() {
        return jpaRepository.findAll()
                .stream()
                .map(BoardMapper::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccessibleBoard> findAllAccessibleByAccountId(long accountId) {
        return jpaRepository.findAllAccessibleByAccountId(accountId)
                .stream()
                .map(BoardRepositoryImpl::toAccessibleBoard)
                .toList();
    }

    private static AccessibleBoard toAccessibleBoard(BoardJpaRepository.AccessibleBoardProjection result) {
        return new AccessibleBoard(BoardMapper.toDomain(result.getBoard()), result.getRole());
    }

    @Override
    @Transactional
    public Board save(Board board) {
        BoardJPA entity = BoardMapper.toJpa(board);

        BoardJPA saved = jpaRepository.save(entity);

        return BoardMapper.toDomain(saved);
    }

    @Override
    public void deleteById(long id) {
        jpaRepository.deleteById(id);
    }
}
