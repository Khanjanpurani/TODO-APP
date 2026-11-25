package org.todo.service;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.todo.dto.NoteResponse;
import org.todo.exception.NoteNotFoundException;
import org.todo.pojos.Attachment;
import org.todo.pojos.Note;
import org.todo.repository.AttachmentRepository;
import org.todo.repository.NoteRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.todo.pojos.Account;
import org.todo.repository.AccountRepository;

import java.util.List;
import java.util.Optional;

@Service
public class NoteService {

    private final NoteRepository noteRepository;
    private final AttachmentRepository attachmentRepository;
    private final AccountRepository accountRepository;


    //CONSTRUCTOR INJECTION
    public NoteService(NoteRepository noteRepository, AttachmentRepository attachmentRepository, AccountRepository accountRepository) {
        this.noteRepository = noteRepository;
        this.attachmentRepository = attachmentRepository;
        this.accountRepository = accountRepository;
    }


    public void addNote(String title, String content, String emoji) {

        String accountId = (String) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        Account account = accountRepository.findById(Integer.parseInt(accountId))
                .orElseThrow(() -> new IllegalStateException("Authenticated account not found"));

        Note note = new Note(title, content, emoji);
        note.setAccount(account);

        noteRepository.save(note);
    }

    public void saveUpdatedNote(Note note){
        noteRepository.save(note);
    }

    public List<Note> getAllNotes() {
        return noteRepository
                .findByAccount_IdOrderByPinnedDescCreatedAtDesc(
                        getAuthenticatedAccountId()
                );
    }

    @Transactional
    public void deleteNote(int id) {
        Note note = getNoteById(id);

        List<Attachment> attachmentList = attachmentRepository.findByNote(note);

        for (Attachment attachment : attachmentList) {
            attachmentRepository.deleteById(attachment.getId());
        }

        noteRepository.delete(note);
    }


    public Note getNoteById(int id) {
        return noteRepository
                .findByIdAndAccount_Id(id, getAuthenticatedAccountId())
                .orElseThrow(() -> new NoteNotFoundException(id));
    }

    public boolean doesNoteExist(int noteID) {
        return noteRepository
                .findByIdAndAccount_Id(noteID, getAuthenticatedAccountId())
                .isPresent();
    }
    public boolean doesAnyNoteExist() {
        return noteRepository.existsByAccount_Id(
                getAuthenticatedAccountId()
        );
    }


    public NoteResponse convertToResponse(Note note) {
        return new NoteResponse(note.getId(), note.getTitle(), note.getContent(), note.getCreatedAt(), note.getEmoji(),note.isPinned());
    }

    public List<NoteResponse> convertToResponseList(List<Note> notes){
        return notes.stream().map(this::convertToResponse).toList();
    }
    public void togglePin(int id) {
        Note note = getNoteById(id);
        note.setPinned(!note.isPinned());
        noteRepository.save(note);
    }

    public List<Note> searchNotes(String keyword) {
        return noteRepository.searchNotesByAccount(
                getAuthenticatedAccountId(),
                keyword
        );
    }

    private int getAuthenticatedAccountId() {
        String accountId = (String) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        return Integer.parseInt(accountId);
    }
}
