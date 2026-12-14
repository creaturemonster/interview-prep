package com.amigoscode.interview.todo;

import com.amigoscode.interview.exception.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class TodoService {

    private final TodoRepository todoRepository;

    public TodoService(TodoRepository todoRepository) {
        this.todoRepository = todoRepository;
    }

    public List<Todo> getAllTodos() {
        return todoRepository.findAllWithDetails();
    }

    public Page<Todo> getAllTodos(Boolean completed, Priority priority, Long userId, String search, Pageable pageable) {
        String s = (search == null || search.isBlank()) ? null : search;
        return todoRepository.search(completed, priority, userId, s, pageable);
    }

    public Todo getTodoById(Long id) {
        return todoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Todo not found with id: " + id));
    }

    public Todo createTodo(Todo todo) {
        todo.setCompleted(false);
        todo.setCreatedAt(LocalDateTime.now());
        return todoRepository.save(todo);
    }

    public Todo updateTodo(Long id, Todo updated) {
        Todo existing = getTodoById(id);
        existing.setTitle(updated.getTitle());
        existing.setDescription(updated.getDescription());
        existing.setPriority(updated.getPriority());
        existing.setDueDate(updated.getDueDate());
        return todoRepository.save(existing);
    }

    public Todo markComplete(Long id) {
        Todo existing = getTodoById(id);
        existing.setCompleted(true);
        return todoRepository.save(existing);
    }

    public void deleteTodo(Long id) {
        todoRepository.deleteById(id);
    }

    public List<Todo> getOverdue() {
        return todoRepository.findOverdue(LocalDate.now());
    }

    public List<Todo> getUpcoming(int days) {
        LocalDate today = LocalDate.now();
        return todoRepository.findUpcoming(today, today.plusDays(days));
    }
}
