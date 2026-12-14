package com.amigoscode.interview.book;

import com.amigoscode.interview.category.CategoryRepository;
import com.amigoscode.interview.common.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Task 4: Mockito unit tests for BookService. */
@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    @Mock
    BookRepository bookRepository;

    @Mock
    CategoryRepository categoryRepository;

    @InjectMocks
    BookService bookService;

    private static Book book(Long id, String title) {
        Book book = new Book();
        book.setId(id);
        book.setTitle(title);
        book.setIsbn("978-0000000000");
        book.setGenre("Horror");
        book.setPrice(new BigDecimal("9.99"));
        return book;
    }

    @Test
    void getAllBooksReturnsBooksFromTheRepository() {
        when(bookRepository.findAll()).thenReturn(List.of(book(1L, "1984"), book(2L, "Dune")));

        List<Book> result = bookService.getAllBooks();

        assertThat(result).extracting(Book::getTitle).containsExactly("1984", "Dune");
    }

    @Test
    void createBookSavesAndReturnsTheBook() {
        Book toSave = book(null, "Carrie");
        when(bookRepository.save(toSave)).thenReturn(book(11L, "Carrie"));

        Book result = bookService.createBook(toSave);

        assertThat(result.getId()).isEqualTo(11L);
        assertThat(result.getTitle()).isEqualTo("Carrie");
        verify(bookRepository).save(toSave);
    }

    @Test
    void deleteBookCallsDeleteById() {
        bookService.deleteBook(7L);

        verify(bookRepository).deleteById(7L);
    }

    @Test
    void getBookByIdReturnsTheBook() {
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book(1L, "1984")));

        assertThat(bookService.getBookById(1L).getTitle()).isEqualTo("1984");
    }

    @Test
    void getBookByIdThrowsForAMissingBook() {
        when(bookRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookService.getBookById(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
