package com.hotel.controller;

import com.hotel.model.User;
import com.hotel.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class AuthController {

    @Autowired private UserService userService;

    @GetMapping("/")
    public String home(HttpSession session) {
        User u = (User) session.getAttribute("user");
        if (u != null) return redirect(u.getRole());
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String loginPage(HttpSession session, Model model,
                            @RequestParam(required=false) String error,
                            @RequestParam(required=false) String msg) {
        if (session.getAttribute("user") != null) return redirect(((User)session.getAttribute("user")).getRole());
        if (error != null) model.addAttribute("error", error);
        if (msg != null) model.addAttribute("msg", msg);
        return "login";
    }

    @PostMapping("/login")
    public String doLogin(@RequestParam String email, @RequestParam String password,
                          HttpSession session, Model model) {
        User u = userService.login(email, password);
        if (u == null) { model.addAttribute("error", "Invalid email or password."); return "login"; }
        session.setAttribute("user", u);
        return redirect(u.getRole());
    }

    @GetMapping("/register")
    public String registerPage(HttpSession session, Model model,
                               @RequestParam(required=false) String error) {
        if (session.getAttribute("user") != null) return redirect(((User)session.getAttribute("user")).getRole());
        if (error != null) model.addAttribute("error", error);
        return "register";
    }

    @PostMapping("/register")
    public String doRegister(@RequestParam String name, @RequestParam String email,
                             @RequestParam String password, @RequestParam(required=false, defaultValue="") String phone,
                             Model model) {
        String result = userService.register(name, email, password, phone);
        if ("success".equals(result)) return "redirect:/login?msg=Registered successfully! Please login.";
        model.addAttribute("error", result);
        return "register";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login?msg=Logged out successfully.";
    }

    private String redirect(String role) {
        return switch (role) {
            case "ADMIN", "MANAGER" -> "redirect:/admin/dashboard";
            case "RECEPTIONIST" -> "redirect:/reception/dashboard";
            default -> "redirect:/guest/dashboard";
        };
    }
}
