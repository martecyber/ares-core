package com.martecyber.ares.detections;

import com.martecyber.ares.projects.Project;
import com.martecyber.ares.projects.ProjectRepository;
import com.martecyber.ares.users.OrgScopeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class DetectionHttpSampleServiceTest {

    private final DetectionHttpSampleRepository repo = mock(DetectionHttpSampleRepository.class);
    private final DetectionRepository detectionRepo = mock(DetectionRepository.class);
    private final ProjectRepository projectRepo = mock(ProjectRepository.class);
    private final DetectionHttpSampleService service =
        new DetectionHttpSampleService(repo, detectionRepo, projectRepo, mock(OrgScopeService.class));

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void capturedTrafficReachesTheTeamButNeverAClient() {
        Detection d = new Detection();
        d.setProjectId(10L);
        Project p = new Project();
        p.setClientsCanViewDetections(true);
        when(detectionRepo.findById(1L)).thenReturn(Optional.of(d));
        when(projectRepo.findById(10L)).thenReturn(Optional.of(p));
        when(repo.findByDetectionId(1L)).thenReturn(List.of(new DetectionHttpSample()));

        authenticate("ROLE_MSSP_OPERATOR");
        assertEquals(1, service.listByDetection(1L).size());
        for (String role : List.of("ROLE_CLIENT_USER", "ROLE_CLIENT_ADMIN")) {
            authenticate(role);
            assertEquals(List.of(), service.listByDetection(1L), role);
        }
    }

    private static void authenticate(String role) {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("1", null, List.of(new SimpleGrantedAuthority(role))));
    }
}
