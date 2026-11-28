package com.example.sudoku.api;

import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * EN: Verifies the pinned Vue browser module is served as JavaScript by the application.
 * PT-BR: Verifica que a aplicação serve o módulo do Vue fixado como JavaScript.
 * ES: Verifica que la aplicación sirve el módulo fijado de Vue como JavaScript.
 */
@SpringBootTest
@AutoConfigureMockMvc
class FrontendResourcesTest {
    @Autowired
    MockMvc mvc;

    @Test
    void servesVueBrowserModuleFromWebJar() throws Exception {
        mvc.perform(get("/webjars/vue/3.5.46/dist/vue.esm-browser.prod.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type",
                        anyOf(startsWith("application/javascript"), startsWith("text/javascript"))))
                .andExpect(content().string(containsString("export")));
    }
}
