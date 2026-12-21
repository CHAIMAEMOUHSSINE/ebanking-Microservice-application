package net.chaimae.notificationservice.controllers;

import net.chaimae.notificationservice.entities.Notification;
import net.chaimae.notificationservice.security.AuthenticatedUser;
import net.chaimae.notificationservice.security.CurrentUserService;
import net.chaimae.notificationservice.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationRestController {

    private final NotificationService notificationService;
    private final CurrentUserService currentUserService;

    public NotificationRestController(NotificationService notificationService, CurrentUserService currentUserService) {
        this.notificationService = notificationService;
        this.currentUserService = currentUserService;
    }

    /**
     * Returns only the notifications of the authenticated client (customer id resolved from the JWT).
     */
    @GetMapping("/me")
    public List<Notification> getMyNotifications(@AuthenticationPrincipal Jwt jwt) {
        AuthenticatedUser user = currentUserService.resolve(jwt);
        return notificationService.getNotificationsForCustomer(user.customerId());
    }
}
