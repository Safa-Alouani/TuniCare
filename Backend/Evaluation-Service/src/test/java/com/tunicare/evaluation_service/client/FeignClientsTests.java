package com.tunicare.evaluation_service.client;

import com.tunicare.evaluation_service.client.feign.AppointmentFeign;
import com.tunicare.evaluation_service.client.feign.ProviderFeign;
import com.tunicare.evaluation_service.client.feign.UserFeign;
import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Traduction des erreurs OpenFeign en codes HTTP clairs. */
class FeignClientsTests {

    private static final Request REQUEST =
            Request.create(Request.HttpMethod.GET, "/", Map.of(), null, new RequestTemplate());
    private static final FeignException NOT_FOUND = new FeignException.NotFound("404", REQUEST, null, null);
    private static final FeignException UNAVAILABLE = new FeignException.ServiceUnavailable("503", REQUEST, null, null);
    private static final FeignException UNAUTHORIZED = new FeignException.Unauthorized("401", REQUEST, null, null);

    private final ProviderFeign providerFeign = mock(ProviderFeign.class);
    private final AppointmentFeign appointmentFeign = mock(AppointmentFeign.class);
    private final UserFeign userFeign = mock(UserFeign.class);

    private static void assertStatus(HttpStatus status, org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode()).isEqualTo(status));
    }

    @Test
    void provider() {
        ProviderClient client = new ProviderClient(providerFeign);
        when(providerFeign.getProvider("absent")).thenThrow(NOT_FOUND);
        when(providerFeign.getProvider("panne")).thenThrow(UNAVAILABLE);
        assertStatus(HttpStatus.NOT_FOUND, () -> client.checkProviderExists("absent"));
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> client.checkProviderExists("panne"));
    }

    @Test
    void appointment() {
        AppointmentClient client = new AppointmentClient(appointmentFeign);
        when(appointmentFeign.getAppointment("absent")).thenThrow(NOT_FOUND);
        when(appointmentFeign.getAppointment("panne")).thenThrow(UNAVAILABLE);
        assertThat(client.getAppointmentById("absent")).isEmpty();
        assertThatThrownBy(() -> client.getAppointmentById("panne")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void user() {
        UserClient client = new UserClient(userFeign);
        when(userFeign.getProfile("expire")).thenThrow(UNAUTHORIZED);
        when(userFeign.getProfile("panne")).thenThrow(UNAVAILABLE);
        assertStatus(HttpStatus.UNAUTHORIZED, () -> client.getCurrentUser(null));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> client.getCurrentUser("expire"));
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> client.getCurrentUser("panne"));
    }
}
