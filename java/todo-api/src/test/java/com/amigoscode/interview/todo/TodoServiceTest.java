package com.amigoscode.interview.todo;

import com.amigoscode.interview.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TodoServiceTest {

    @Mock
    TodoRepository todoRepository;

    @InjectMocks
    TodoService todoService;

    private Todo todo(long id, String title) {
        Todo t = new Todo();
        t.setId(id);
        t.setTitle(title);
        t.setPriority(Priority.HIGH);
        return t;
    }

    @Test
    void getAllTodosReturnsRepositoryResults() {
        when(todoRepository.findAllWithDetails()).thenReturn(List.of(todo(1, "a"), todo(2, "b")));
        assertThat(todoService.getAllTodos()).hasSize(2);
        verify(todoRepository).findAllWithDetails();
    }

    @Test
    void createTodoSetsIncompleteAndSaves() {
        Todo in = todo(0, "new");
        when(todoRepository.save(any(Todo.class))).thenAnswer(inv -> inv.getArgument(0));
        Todo out = todoService.createTodo(in);
        assertThat(out.getCompleted()).isFalse();
        assertThat(out.getCreatedAt()).isNotNull();
        verify(todoRepository).save(in);
    }

    @Test
    void deleteTodoDelegates() {
        todoService.deleteTodo(5L);
        verify(todoRepository).deleteById(5L);
    }

    @Test
    void getTodoByIdFound() {
        when(todoRepository.findById(1L)).thenReturn(Optional.of(todo(1, "x")));
        assertThat(todoService.getTodoById(1L).getTitle()).isEqualTo("x");
    }

    @Test
    void getTodoByIdMissingThrows() {
        when(todoRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> todoService.getTodoById(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateTodoOnlyChangesAllowedFields() {
        Todo existing = todo(1, "old");
        existing.setCompleted(false);
        when(todoRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(todoRepository.save(any(Todo.class))).thenAnswer(inv -> inv.getArgument(0));
        Todo upd = todo(99, "new");
        upd.setCompleted(true);
        Todo out = todoService.updateTodo(1L, upd);
        assertThat(out.getTitle()).isEqualTo("new");
        assertThat(out.getCompleted()).isFalse();
        assertThat(out.getId()).isEqualTo(1L);
    }

    @Test
    void markCompleteIsIdempotent() {
        Todo existing = todo(1, "x");
        existing.setCompleted(true);
        when(todoRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(todoRepository.save(any(Todo.class))).thenAnswer(inv -> inv.getArgument(0));
        assertThat(todoService.markComplete(1L).getCompleted()).isTrue();
    }
}
