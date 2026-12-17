package com.mkp.petservice.service;

import com.mkp.api.PetProfileFeignClient;
import com.mkp.common.dto.PetProfileVO;
import com.mkp.common.dto.PetServiceAskDTO;
import com.mkp.common.result.R;
import com.mkp.petservice.client.DeepSeekClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 宠物养护建议。
 *
 * 与另外两个 AI 节点的边界：
 *   · 智能助手：通用知识 + 平台资源检索，不针对具体某只宠物的身体状况；
 *   · 宠物服务（本类）：必须绑定这一只宠物 + 它现在的表现，输出「判断 / 护理 / 就医阈值 / 饮食原则」；
 *   · 智能食谱：给到克数与热量的配餐方案，本类只给饮食原则、不产出配餐方案。
 *
 * 宠物档案优先：传了 petProfileId 就读 mkp-recipe 的档案（体重/绝育/过敏/慢性病），
 * 读不到再退回表单手填，避免「同一份宠物数据三处维护」。
 */
@Service
public class PetAdviceService {

    private static final Logger log = LoggerFactory.getLogger(PetAdviceService.class);

    private static final String SYSTEM_PROMPT =
            "你是一位资深的宠物健康自查助手。你的任务是根据用户提供的宠物信息（物种、品种、年龄阶段、体重、绝育、过敏/慢性病等）"
            + "和它当前的具体异常表现，输出一份结构化的健康自查报告。请用中文回答，使用 Markdown 格式，条理清晰，避免空话套话。\n"
            + "边界与要求：\n"
            + "1. 只做健康自查梳理，不做确诊，不开处方药名与剂量；拿不准就明确建议就医；\n"
            + "2. 必须紧扣用户描述的具体表现，不要写成通用养护科普；如果缺少关键信息（开始时间、频率/次数、精神食欲、排泄/呼吸等），"
            + "在报告开头用一小段列出还需要补充的信息；\n"
            + "3. 饮食只给原则（能吃/不能吃、少量多餐、暂停零食等），不要给出具体克数与热量配餐方案"
            + "（具体配餐请引导用户使用「智能食谱」）；\n"
            + "4. 必须给出可观察的「就医阈值」：出现哪些现象、持续多久就必须去医院；\n"
            + "5. 你只处理宠物当前的健康表现；如果用户问的是找帖子、找寄养、平台操作或闲聊，简短说明边界并引导去「智能助手」。";

    private final DeepSeekClient deepSeekClient;
    private final PetProfileFeignClient petProfileFeignClient;

    public PetAdviceService(DeepSeekClient deepSeekClient,
                            PetProfileFeignClient petProfileFeignClient) {
        this.deepSeekClient = deepSeekClient;
        this.petProfileFeignClient = petProfileFeignClient;
    }

    public String generateAdvice(Long userId, PetServiceAskDTO dto) {
        PetProfileVO profile = loadProfile(userId, dto);
        return deepSeekClient.chat(SYSTEM_PROMPT, buildPrompt(dto, profile));
    }

    /** 档案服务不可用不算失败：降级为使用表单填的数据，只是提示会少一些 */
    private PetProfileVO loadProfile(Long userId, PetServiceAskDTO dto) {
        if (dto.getPetProfileId() == null || userId == null) {
            return null;
        }
        try {
            R<PetProfileVO> r = petProfileFeignClient.get(dto.getPetProfileId(), userId);
            if (r != null && r.getCode() == R.SUCCESS && r.getData() != null) {
                return r.getData();
            }
            log.warn("读取宠物档案失败，降级为手动填写：{}", r == null ? "null" : r.getMessage());
        } catch (Exception e) {
            log.warn("读取宠物档案异常，降级为手动填写：{}", e.getMessage());
        }
        return null;
    }

    private String buildPrompt(PetServiceAskDTO dto, PetProfileVO profile) {
        String species = profile != null && notBlank(profile.getSpecies()) ? profile.getSpecies() : dto.getSpecies();
        String breed = profile != null && notBlank(profile.getBreed()) ? profile.getBreed() : dto.getBreed();
        Integer ageMonth = profile != null && profile.getAgeMonth() != null && profile.getAgeMonth() > 0
                ? profile.getAgeMonth() : dto.getAgeMonth();
        String weight = profile != null && profile.getWeightKg() != null
                ? profile.getWeightKg().toPlainString() : (dto.getWeightKg() == null ? null : String.valueOf(dto.getWeightKg()));
        Integer gender = profile != null && profile.getGender() != null ? profile.getGender() : dto.getGender();

        StringBuilder sb = new StringBuilder();
        sb.append("请根据以下宠物信息和当前异常表现，生成一份结构化的健康自查报告（不是诊断）：\n");
        sb.append("- 物种：").append(nvl(species)).append("\n");
        sb.append("- 品种：").append(nvl(breed)).append("\n");
        sb.append("- 月龄：").append(ageMonth == null ? "未知" : ageMonth + " 个月").append("\n");
        sb.append("- 体重：").append(weight == null ? "未知" : weight + " kg").append("\n");
        sb.append("- 性别：").append(genderText(gender)).append("\n");

        if (profile != null) {
            sb.append("- 绝育：").append(neuteredText(profile.getNeutered())).append("\n");
            sb.append("- 活动量：").append(activityText(profile.getActivity())).append("\n");
            if (notBlank(profile.getAllergies())) {
                sb.append("- 已知过敏：").append(profile.getAllergies()).append("（方案里必须排除）\n");
            }
            if (notBlank(profile.getDiseases())) {
                sb.append("- 已知慢性病：").append(profile.getDiseases()).append("（方案必须考虑这些限制）\n");
            }
        }
        if (dto.getExtra() != null && !dto.getExtra().isBlank()) {
            sb.append("- 当前表现 / 想咨询的问题：").append(dto.getExtra()).append("\n");
        }
        sb.append("\n请严格按以下四部分输出（Markdown 二级标题）：\n");
        sb.append("## 一、初步判断（可能原因，明确说明不能替代兽医）\n");
        sb.append("## 二、现在可以做的家庭护理\n");
        sb.append("## 三、必须就医的阈值（具体到现象与时间）\n");
        sb.append("## 四、饮食与生活注意事项（只给原则，不给克数配餐）\n");
        return sb.toString();
    }

    private String nvl(String v) {
        return v == null || v.isBlank() ? "未知" : v;
    }

    private boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private String genderText(Integer gender) {
        if (gender == null) return "未知";
        switch (gender) {
            case 1: return "公";
            case 2: return "母";
            default: return "未知";
        }
    }

    private String neuteredText(Integer v) {
        if (v == null || v == 2) return "未知";
        return v == 1 ? "已绝育" : "未绝育";
    }

    private String activityText(Integer v) {
        if (v == null) return "中等";
        return v <= 1 ? "低" : (v >= 3 ? "高" : "中等");
    }
}
