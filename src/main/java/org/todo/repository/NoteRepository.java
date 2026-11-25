package org.todo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.todo.pojos.Note;

import java.util.List;
import java.util.Optional;


// Spring Data JPA scans for interfaces extending JpaRepository at startup.
// It finds this interface and generates a full implementation automatically in memory.
// That implementation is registered as a Spring bean and linked to the NOTE table.
// JpaRepository<Note, Integer> means — manage Note entity whose primary key is Integer.
// We get save(), findById(), findAll(), deleteById(), existsById() etc for free.
//JpaRepository<Note,Integer> - note -entity being managed, integer its primary key
public interface NoteRepository extends JpaRepository<Note,Integer> {

    //FOR LISTING THE PINNED NOTES ON TOP WHEN DISPLAYING ALL NOTES
    @Deprecated
    List<Note> findAllByOrderByPinnedDescCreatedAtDesc();

    //FOR SEARCHING FROM TITLE,CONTENT OR EMOJI SEARCHING
    @Deprecated
    List<Note>findByTitleContainingIgnoreCaseOrContentContainingIgnoreCaseOrEmojiContaining( String title, String content, String emoji);

    List<Note> findByAccount_IdOrderByPinnedDescCreatedAtDesc(int accountId);

    Optional<Note> findByIdAndAccount_Id(int id, int accountId);

    boolean existsByAccount_Id(int accountId);

    @Query("""
    SELECT n FROM Note n
    WHERE n.account.id = :accountId
      AND (
          LOWER(n.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
          OR LOWER(n.content) LIKE LOWER(CONCAT('%', :keyword, '%'))
          OR LOWER(n.emoji) LIKE LOWER(CONCAT('%', :keyword, '%'))
      )
    """)
    List<Note> searchNotesByAccount(
            @Param("accountId") int accountId,
            @Param("keyword") String keyword
    );
}
