package com.freetravel.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class M10FlightApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void hotDealsReturnPriceSortedList() throws Exception {
        mockMvc.perform(get("/api/v1/flight/deals/hot").param("limit", "8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.length()").value(lessThanOrEqualTo(8)))
                .andExpect(jsonPath("$.data[0].origin").isNotEmpty())
                .andExpect(jsonPath("$.data[0].destination").isNotEmpty())
                .andExpect(jsonPath("$.data[0].price").isNumber())
                .andExpect(jsonPath("$.data[0].departDate").isNotEmpty())
                .andExpect(jsonPath("$.data[0].airline").isNotEmpty())
                .andExpect(jsonPath("$.data[0].currency").value("CNY"));
    }

    @Test
    void dealsToTokyoInSeptember() throws Exception {
        mockMvc.perform(get("/api/v1/flight/deals/to")
                        .param("destination", "TYO")
                        .param("month", "2026-09"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.data[*].destination", everyItem(is("TYO"))))
                .andExpect(jsonPath("$.data[*].departDate", everyItem(startsWith("2026-09"))))
                .andExpect(jsonPath("$.data[0].price").value(lessThanOrEqualTo(1280)));
    }

    @Test
    void searchShaToTyoWithFlexDays() throws Exception {
        mockMvc.perform(get("/api/v1/flight/search")
                        .param("origin", "SHA")
                        .param("destination", "TYO")
                        .param("date", "2026-09-08")
                        .param("flexDays", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data[*].origin", everyItem(is("SHA"))))
                .andExpect(jsonPath("$.data[*].destination", everyItem(is("TYO"))));
    }

    @Test
    void reverseSearchAnyOriginToTokyoUnderMaxPrice() throws Exception {
        mockMvc.perform(get("/api/v1/flight/search/reverse")
                        .param("destination", "TYO")
                        .param("from", "2026-09-01")
                        .param("to", "2026-09-30")
                        .param("maxPrice", "2000")
                        .param("sort", "price_asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.data[*].destination", everyItem(is("TYO"))))
                .andExpect(jsonPath("$.data[*].origin", hasItems("SHA", "CAN", "PEK")))
                .andExpect(jsonPath("$.data[*].price", everyItem(lessThanOrEqualTo(2000))))
                .andExpect(jsonPath("$.data[0].price").value(lessThanOrEqualTo(1180)));
    }

    @Test
    void reverseSearchAcceptsDateRangeQuery() throws Exception {
        mockMvc.perform(get("/api/v1/flight/search/reverse")
                        .param("destination", "BKK")
                        .param("dateRange", "2026-09-01,2026-09-30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].destination", everyItem(is("BKK"))));
    }

    @Test
    void reverseRequiresDestination() throws Exception {
        mockMvc.perform(get("/api/v1/flight/search/reverse"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    @Test
    void dealsToRequiresDestination() throws Exception {
        mockMvc.perform(get("/api/v1/flight/deals/to"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    @Test
    void reverseMaxPriceFiltersExpensiveRoutes() throws Exception {
        mockMvc.perform(get("/api/v1/flight/search/reverse")
                        .param("destination", "PAR")
                        .param("from", "2026-09-01")
                        .param("to", "2026-09-30")
                        .param("maxPrice", "2000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }
}
