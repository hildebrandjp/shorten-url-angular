package com.shortener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shortener.shared.Routes;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "app.public-url=https://sho.rt",
        "app.auth.username=operator",
        "app.auth.password-hash=$2b$04$GAkvL8lFgO0cWvHQKc7XYuO4MYImyGd5PQFi0BRwhtU8v5i8oWnla"
})
@AutoConfigureMockMvc
class ApiIT {
    private static final String LOGIN = """
            {"username":"operator","password":"test-password"}
            """;
    private static final String LINK = """
            {"url":"https://example.org/article"}
            """;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private MockHttpServletRequestBuilder submit(String path, String body, Cookie csrf) {
        return post(path).cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void creationRequiresAnActiveSessionAndLookupIsPublic() throws Exception {
        var csrf = mvc.perform(get(Routes.CSRF)).andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        mvc.perform(post(Routes.LOGIN).contentType(MediaType.APPLICATION_JSON).content(LOGIN))
                .andExpect(status().isForbidden());
        mvc.perform(submit(Routes.LOGIN, LOGIN.replace("test-password", "wrong"), csrf))
                .andExpect(status().isUnauthorized());
        mvc.perform(submit(Routes.SHORTEN, LINK, csrf)).andExpect(status().isUnauthorized());

        var session = mvc.perform(submit(Routes.LOGIN, LOGIN, csrf))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("operator"))
                .andReturn().getResponse().getCookie("SHORTENER_SESSION");
        assertThat(session.isHttpOnly()).isTrue();
        assertThat(session.getSecure()).isTrue();
        assertThat(session.getMaxAge()).isNegative();
        mvc.perform(get(Routes.SESSION).cookie(session))
                .andExpect(cookie().doesNotExist("XSRF-TOKEN"))
                .andExpect(jsonPath("$.username").value("operator"));
        var invalid = new Cookie(session.getName(), session.getValue() + "invalid");
        mvc.perform(get(Routes.SESSION).cookie(invalid)).andExpect(status().isUnauthorized());
        mvc.perform(post(Routes.SHORTEN).cookie(session).contentType(MediaType.APPLICATION_JSON).content(LINK))
                .andExpect(status().isForbidden());

        mvc.perform(submit(Routes.SHORTEN, "{\"url\":\"javascript:alert(1)\"}", csrf).cookie(session))
                .andExpect(status().isBadRequest());
        var result = mvc.perform(submit(Routes.SHORTEN, LINK, csrf).cookie(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var code = json.readTree(result).at("/data/urlCode").asText();
        mvc.perform(get(Routes.SHORTEN).param("code", code))
                .andExpect(jsonPath("$.data.shortUrl").value("https://sho.rt/" + code))
                .andExpect(jsonPath("$.data.longUrl").value("https://example.org/article"));
        mvc.perform(get(Routes.SHORTEN).param("code", "missing")).andExpect(status().isNotFound());
        mvc.perform(submit(Routes.LOGOUT, "", csrf).cookie(session)).andExpect(status().isNoContent());
        mvc.perform(get(Routes.SESSION).cookie(session)).andExpect(status().isUnauthorized());
        mvc.perform(get(Routes.SHORTEN).param("code", code).cookie(session)).andExpect(status().isOk());
        mvc.perform(submit(Routes.LOGIN, LOGIN, csrf).cookie(session)).andExpect(status().isOk());
    }

    @Test
    void publicSignupCreatesAReusableAccountAndSession() throws Exception {
        var csrf = mvc.perform(get(Routes.CSRF)).andReturn().getResponse().getCookie("XSRF-TOKEN");
        var body = LOGIN.replace("operator", "new_user");
        mvc.perform(post(Routes.SIGNUP).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(submit(Routes.SIGNUP, LOGIN, csrf)).andExpect(status().isConflict());
        mvc.perform(submit(Routes.SIGNUP, body.replace("test-password", "short"), csrf))
                .andExpect(status().isBadRequest());
        mvc.perform(submit(Routes.SIGNUP, body.replace("test-password", "é".repeat(40)), csrf))
                .andExpect(status().isBadRequest());
        var session = mvc.perform(submit(Routes.SIGNUP, body, csrf))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.username").value("new_user"))
                .andReturn().getResponse().getCookie("SHORTENER_SESSION");
        mvc.perform(submit(Routes.SHORTEN, LINK, csrf).cookie(session)).andExpect(status().isOk());
        mvc.perform(submit(Routes.LOGOUT, "", csrf).cookie(session)).andExpect(status().isNoContent());
        mvc.perform(submit(Routes.SIGNUP, body.replace("new_user", "NEW_USER"), csrf))
                .andExpect(status().isConflict());
        mvc.perform(submit(Routes.LOGIN, body, csrf)).andExpect(status().isOk());
    }
}
