package com.amigoscode.interview.author;

import com.amigoscode.interview.common.ConflictException;
import com.amigoscode.interview.common.ResourceNotFoundException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuthorService {

    private final AuthorRepository authorRepository;

    public AuthorService(AuthorRepository authorRepository) {
        this.authorRepository = authorRepository;
    }

    public List<Author> getAllAuthors() {
        return authorRepository.findAll();
    }

    public Author getAuthorById(Long id) {
        return authorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Author not found"));
    }

    @Caching(evict = {
            @CacheEvict(value = "books", allEntries = true),
            @CacheEvict(value = "bookPages", allEntries = true),
            @CacheEvict(value = "bookById", allEntries = true)})
    public Author createAuthor(Author author) {
        author.setId(null);
        author.setCreatedAt(LocalDateTime.now());
        return authorRepository.save(author);
    }

    // Task 11: a cached book embeds its author's name, so a rename must evict the book caches.
    @Caching(evict = {
            @CacheEvict(value = "books", allEntries = true),
            @CacheEvict(value = "bookPages", allEntries = true),
            @CacheEvict(value = "bookById", allEntries = true)})
    public Author updateAuthor(Long id, Author updatedAuthor) {
        Author existingAuthor = getAuthorById(id);
        existingAuthor.setName(updatedAuthor.getName());
        existingAuthor.setBio(updatedAuthor.getBio());
        return authorRepository.save(existingAuthor);
    }

    // Task 3: refuse with 409 when the author still has books instead of failing on the FK.
    @Caching(evict = {
            @CacheEvict(value = "books", allEntries = true),
            @CacheEvict(value = "bookPages", allEntries = true),
            @CacheEvict(value = "bookById", allEntries = true)})
    @Transactional
    public void deleteAuthor(Long id) {
        Author author = getAuthorById(id);
        if (author.getBooks() != null && !author.getBooks().isEmpty()) {
            throw new ConflictException("Author cannot be deleted because the author has books");
        }
        authorRepository.delete(author);
    }
}
