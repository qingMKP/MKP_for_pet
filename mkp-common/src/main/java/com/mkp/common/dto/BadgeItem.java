package com.mkp.common.dto;

/**
 * 徽章展示项：既用于「我的徽章墙」，也用于打卡成功后弹出的新徽章提示。
 */
public class BadgeItem {
    private String code;
    private String name;
    private String icon;
    private String description;
    private boolean earned;

    public BadgeItem() {}

    public BadgeItem(String code, String name, String icon, String description, boolean earned) {
        this.code = code;
        this.name = name;
        this.icon = icon;
        this.description = description;
        this.earned = earned;
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isEarned() { return earned; }
    public void setEarned(boolean earned) { this.earned = earned; }
}
