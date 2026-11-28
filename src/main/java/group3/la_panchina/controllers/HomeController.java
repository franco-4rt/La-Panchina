package group3.la_panchina.controllers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import group3.la_panchina.models.MenuItemModel;
import group3.la_panchina.models.MenuItemModel.MenuType;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.AnnouncementRepository;
import group3.la_panchina.repositories.MenuItemRepository;
import jakarta.servlet.http.HttpSession;

@Controller
public class HomeController {

    private final MenuItemRepository repo;

    private final AnnouncementRepository announcementRepo;

    public HomeController(MenuItemRepository repository, AnnouncementRepository announcementRepo) {
        this.repo = repository;
        this.announcementRepo = announcementRepo;
    }

    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("announcement", announcementRepo.findFirstByOrderByCreatedAtDesc().orElse(null));
        return "index";
    }

    @GetMapping("/menu")
    public String menu(@RequestParam(defaultValue = "BREAKFAST") MenuType type,
                    HttpSession session, Model model) {
        Map<String, List<MenuItemModel>> grouped = repo.findByMenuType(type, Sort.by("id")).stream()
            .collect(Collectors.groupingBy(
                item -> item.getCategory() == null ? "Otros" : item.getCategory(),
                LinkedHashMap::new,
                Collectors.toList()));

        model.addAttribute("grouped", grouped);
        model.addAttribute("type", type);
        model.addAttribute("isAdmin",
            session.getAttribute("session_user") instanceof User u && "ADMIN".equals(u.getRole()));
        return "menu";
    }
}