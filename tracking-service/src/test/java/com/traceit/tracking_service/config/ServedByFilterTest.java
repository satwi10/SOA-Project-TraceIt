package com.traceit.tracking_service.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

public class ServedByFilterTest {

    @Test
    void doFilterInternal_SetsXServedByHeaderAndContinuesChain() throws Exception {
        ServedByFilter filter = new ServedByFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/tracking/SWIFT-1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertThat(response.getHeader(ServedByFilter.SERVED_BY_HEADER))
                .isNotNull()
                .isNotBlank();
        verify(chain).doFilter(request, response);
    }
}

