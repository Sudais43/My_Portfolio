package com.sudais.portfolio;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("portfolio.profile")
public record SiteProfile(
        String name,
        String label,
        String description,
        String heroImage,
        String aboutSummary,
        String aboutHeadline,
        String aboutDescription,
        String avatar,
        String email,
        List<Social> socials,
        List<Skill> skills,
        List<Technology> technologies,
        List<Experience> experiences
) {
    public record Social(String name, String href) {}
    public record Skill(String name, String description, String thumbnail) {}
    public record Technology(String name, String image) {}
    public record Experience(String name, String company, String location, String duration, List<String> highlights) {}
}
