package com.amigoscode.interview.comment;

import com.amigoscode.interview.exception.ResourceNotFoundException;
import com.amigoscode.interview.todo.Todo;
import com.amigoscode.interview.todo.TodoRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final TodoRepository todoRepository;

    public CommentService(CommentRepository commentRepository, TodoRepository todoRepository) {
        this.commentRepository = commentRepository;
        this.todoRepository = todoRepository;
    }

    public List<Comment> getCommentsByTodoId(Long todoId) {
        return commentRepository.findByTodoId(todoId);
    }

    public Comment createComment(Long todoId, Comment comment) {
        Todo todo = todoRepository.findById(todoId)
                .orElseThrow(() -> new ResourceNotFoundException("Todo not found with id: " + todoId));
        comment.setTodo(todo);
        comment.setCreatedAt(LocalDateTime.now());
        return commentRepository.save(comment);
    }
}
