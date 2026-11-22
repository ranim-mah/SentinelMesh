package tn.sentinelmesh.backend;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/recoveries")
public class RecoveryController {

    private final RecoveryDatabase recoveryDatabase;

    public RecoveryController(RecoveryDatabase recoveryDatabase) {
        this.recoveryDatabase = recoveryDatabase;
    }

    @GetMapping
    public List<Map<String, Object>> getAllRecoveries() {
        return recoveryDatabase.findAllRecoveries();
    }
}
