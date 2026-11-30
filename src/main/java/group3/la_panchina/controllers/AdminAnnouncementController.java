package group3.la_panchina.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import group3.la_panchina.models.AnnouncementModel;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.AnnouncementRepository;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;



@Controller 
@RequestMapping ("/admin/announcements")
public class AdminAnnouncementController {
    
    private final AnnouncementRepository repo;

    public AdminAnnouncementController(AnnouncementRepository repo){
        this.repo = repo;
    }

    private boolean notAdmin(HttpSession session) {
        User user = (User) session.getAttribute("session_user");
        return user == null || !"ADMIN".equalsIgnoreCase(user.getRole());
    }

    @GetMapping
    public String list(HttpSession session, Model model) {
        if (notAdmin(session)) return "redirect:/login";
        model.addAttribute("announcements", repo.findAllByOrderByCreatedAtDesc());
        model.addAttribute("announcement", new AnnouncementModel());
        return "adminAnnouncements";
    }
    
    @PostMapping
    public String post(@Valid  @ModelAttribute ("announcement") AnnouncementModel announcement,
                        BindingResult result, HttpSession session, Model model) {
        if (notAdmin(session)) return "redirect:/login";
        if (result.hasErrors()){
            model.addAttribute("announcements", repo.findAllByOrderByCreatedAtDesc());
            return "adminAnnouncements";
        }
        announcement.setId(null);
        repo.save(announcement);
        return "redirect:/admin/announcements";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, HttpSession session) {
        if(notAdmin(session)) return "redirect:/login";
        repo.deleteById(id);
        return "redirect:/admin/announcements";
    }
    
}
