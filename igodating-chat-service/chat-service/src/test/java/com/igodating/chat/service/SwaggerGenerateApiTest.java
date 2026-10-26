package com.igodating.chat.service;

import com.igodating.chat.service.service.ChatService;
import com.igodating.chat.service.service.restrictions.ChatRestrictionsService;
import com.igodating.commons.config.ExceptionDetailsConfiguration;
import com.igodating.user.api.connector.UserServiceConnector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.ManagementWebSecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@SpringBootTest
@TestPropertySource(locations = "classpath:application-swagger-generate-test.properties")
@ActiveProfiles("test")
public class SwaggerGenerateApiTest {

    private static final String ARTIFACT = "chat-service";

    @Autowired
    private WebApplicationContext context;
    private MockMvc mockMvc;
    @MockitoBean
    private ChatService chatService;
    @MockitoBean
    private ChatRestrictionsService chatRestrictionsService;
    @MockitoBean
    private UserServiceConnector userServiceConnector;

    @BeforeEach
    public void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context).build();
    }

    @Test
    public void generateJson() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get("/v3/api-docs").accept(MediaType.APPLICATION_JSON))
                .andDo((result) -> {
                    Path pathToFile = Paths.get("docs/swagger/" + ARTIFACT + "-swagger.json");
                    Files.createDirectories(pathToFile.getParent());
                    result.getResponse().setCharacterEncoding("UTF-8");
                    final String contentAsString = result.getResponse().getContentAsString();
                    try (PrintWriter out = new PrintWriter(pathToFile.toFile())) {
                        out.println(contentAsString);
                    }
                });
    }

    @SpringBootApplication(scanBasePackages = "com.igodating.chat.service.controller", exclude = {
            DataSourceAutoConfiguration.class,
            UserDetailsServiceAutoConfiguration.class,
            SecurityAutoConfiguration.class,
            ServletWebSecurityAutoConfiguration.class,
            ManagementWebSecurityAutoConfiguration.class})
    @Import({ExceptionDetailsConfiguration.class})
    public static class TestConfig {
    }
}
