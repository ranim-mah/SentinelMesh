package tn.sentinelmesh.backend;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertDatabase alertDatabase;

    public AlertController(AlertDatabase alertDatabase) {
        this.alertDatabase = alertDatabase;
    }

    @GetMapping
    public List<Map<String, Object>> getAllAlerts() {
        return alertDatabase.findAllAlerts();
    }
}
