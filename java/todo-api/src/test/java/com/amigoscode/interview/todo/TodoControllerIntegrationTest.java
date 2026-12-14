package com.amigoscode.interview.todo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class TodoControllerIntegrationTest {

    @Autowired
    WebApplicationContext context;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void getAllTodosReturnsSeedData() throws Exception {
        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(org.hamcrest.Matchers.greaterThanOrEqualTo(12)));
    }

    @Test
    void getTodoByIdWorks() throws Exception {
        mockMvc.perform(get("/api/todos/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Buy groceries"));
    }

    @Test
    void createTodoWorks() throws Exception {
        mockMvc.perform(post("/api/todos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Integration todo\",\"description\":\"d\",\"priority\":\"MEDIUM\",\"dueDate\":\"2030-01-01\",\"user\":{\"id\":1}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Integration todo"));
    }

    @Test
    void createTodoValidationFails() throws Exception {
        mockMvc.perform(post("/api/todos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteTodoWorks() throws Exception {
        // create then delete to avoid disturbing seed assertions in other tests sharing context
        String body = mockMvc.perform(post("/api/todos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"To delete\",\"description\":\"d\",\"priority\":\"LOW\",\"user\":{\"id\":1}}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int start = body.indexOf("\"id\":") + 5;
        String id = body.substring(start, body.indexOf(',', start)).trim();
        mockMvc.perform(delete("/api/todos/" + id)).andExpect(status().isNoContent());
    }

    @Test
    void markCompleteWorks() throws Exception {
        mockMvc.perform(patch("/api/todos/2/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true));
    }
}
