package tz.go.tanroads.billing.web;

import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tz.go.tanroads.billing.api.MeDto;

@RestController
public class MeController {
    @GetMapping("/api/me")
    MeDto me(Authentication auth) {
        List<String> roles = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .map(a -> a.replace("ROLE_", "")).toList();
        String display = roles.contains("CHECKER") ? "Finance (checker)" : "Revenue officer (maker)";
        return new MeDto(auth.getName(), display, roles);
    }
}
