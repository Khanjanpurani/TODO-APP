package org.todo.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.todo.dto.AttachmentResponse;
import org.todo.dto.CreateNoteRequest;
import org.todo.dto.NoteResponse;
import org.todo.dto.UpdateNoteRequest;
import org.todo.pojos.Attachment;
import org.todo.pojos.Note;
import org.todo.service.NoteService;
import org.todo.service.StorageService;

import java.util.List;


@RestController
public class NotesController {

    private final NoteService noteService;
    private final StorageService storageService;

    public NotesController(NoteService noteService, StorageService storageService) {
        this.noteService = noteService;
        this.storageService = storageService;
    }

//    @Autowired
//     NoteRepository noteRepository;
    //@Autowired
    //NoteService noteService;//This is field injection
  //  @Autowired
    //StorageService storageService;
//    private List<Note> notes;
//    private int noteID=0;


    //TODO USE PROPERTY EDITOR TO PREPROCESS NOTES AND CONVERT THE NOTE URL ENCODED and ADD LOGS

    //ADDING A NOTE
    @RequestMapping(value = "/notes", method = {RequestMethod.POST})
    ResponseEntity<String> addNotes(@Valid @RequestBody CreateNoteRequest request) {
        noteService.addNote(request.getTitle(), request.getContent(), request.getEmoji());
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body("note added successfully");
    }

    //REMOVING A NOTE
    @DeleteMapping(value = "/notes/{id}")
    ResponseEntity<String> removeNotes(@PathVariable("id") int noteID ){
//        if (!noteService.doesNoteExist(noteID)) {
//            throw new NoteNotFoundException(noteID);
//        }
        noteService.deleteNote(noteID);
        return ResponseEntity.status(HttpStatus.OK).body("note removed successfully");
    }

    //VIEWING ALL NOTES
    @GetMapping(value = "/notes")
    ResponseEntity<List<NoteResponse>> showNotes(){
        List<NoteResponse>noteResponses = noteService.convertToResponseList(noteService.getAllNotes());
        //if(noteService.doesAnyNoteExist()){
            return ResponseEntity.status(HttpStatus.OK).body(noteResponses);
//        }else {
//            return ResponseEntity.status(HttpStatus.OK).body("NO notes Present");
//        }
    }

    //VIEWING A NOTE
    @GetMapping(value = "/notes/{id}")
    ResponseEntity<NoteResponse> showANote(@PathVariable("id") int noteID){

        Note note = noteService.getNoteById(noteID);

        return ResponseEntity
                .status(HttpStatus.OK)
                .body(noteService.convertToResponse(note));
    }

    //EDITING A NOTE
    @PatchMapping(value = "/notes/{id}")
        ResponseEntity<String> editNote( @PathVariable("id") int noteID,@Valid @RequestBody UpdateNoteRequest request) {

        Note toUpdateNote = noteService.getNoteById(noteID);

        if (request.getTitle() != null) toUpdateNote.setTitle(request.getTitle());
        if (request.getContent() != null) toUpdateNote.setContent(request.getContent());
        if (request.getEmoji() != null) toUpdateNote.setEmoji(request.getEmoji());
        noteService.saveUpdatedNote(toUpdateNote);
        return ResponseEntity.status(HttpStatus.OK).body("Note edited successfully");
    }

    @PatchMapping(value = "/notes/{id}/pin")
    ResponseEntity<String> togglePin(@PathVariable("id") int noteID) {

        noteService.togglePin(noteID);

        return ResponseEntity
                .status(HttpStatus.OK)
                .body("Note pin status updated successfully");
    }

    @GetMapping(value = "/notes/search")
    ResponseEntity<List<NoteResponse>>searchNotes(@RequestParam ("keyword") String keyword){
        List<Note> notes = noteService.searchNotes(keyword);
        return ResponseEntity
                .status(HttpStatus.OK)
                .body(noteService.convertToResponseList(notes));
    }

    //FILE UPLOAD
    @PostMapping("/notes/{id}/attachments")
    ResponseEntity<String> uploadFile(@PathVariable("id") int noteID, @RequestParam("file") MultipartFile file) {
        Note note = noteService.getNoteById(noteID);
        storageService.store(file, note);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body("File uploaded successfully");
    }

    //List All attachments of the Note
    //TODO THIS ENDPOINT SENDS FILE DATA AS WELL IN RESPONSE REMOVE THAT SEND ONLY METADATA
    @GetMapping("/notes/{id}/attachments")
    ResponseEntity<List<AttachmentResponse>> getAttachments(@PathVariable("id") int noteID) {

        Note note = noteService.getNoteById(noteID);

        return ResponseEntity
                .status(HttpStatus.OK)
                .body(storageService.getAllAttachmentByNote(note));
    }

    //Download Attachment
    @GetMapping("/notes/{noteId}/attachments/{attachmentId}")
    ResponseEntity<byte[]> downloadAttachment(
            @PathVariable int noteId,
            @PathVariable int attachmentId) {

        Note note = noteService.getNoteById(noteId);

        Attachment attachment = storageService.getAttachment(note, attachmentId);

        return ResponseEntity
                .status(HttpStatus.OK)
                .contentType(MediaType.parseMediaType(attachment.getContentType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + attachment.getOriginalFileName() + "\""
                )
                .body(attachment.getData());
    }

    @DeleteMapping("/notes/{noteId}/attachments/{attachmentId}")
    ResponseEntity<String> deleteAttachment(
            @PathVariable int noteId,
            @PathVariable int attachmentId) {

        Note note = noteService.getNoteById(noteId);

        storageService.deleteAttachment(note, attachmentId);

        return ResponseEntity
                .status(HttpStatus.OK)
                .body("Attachment deleted successfully");
    }
}
