package com.banksentryx.engine;

import com.banksentryx.domain.SecurityEvent;
import com.banksentryx.util.JsonUtil;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Computes a deterministic risk score (0-100) from event attributes.
 * Combines: amount risk, channel risk, indicator risk, frequency hint.
 * No AI — pure deterministic so policy enforcement can rely on it.
 */
@Component
public class RiskScorer {

    public RiskResult score(SecurityEvent ev) {
        Map<String, Object> attrs = ev.getAttributesJson() == null ? Map.of() :
                JsonUtil.fromJson(ev.getAttributesJson(), Map.class);
        if (attrs == null) attrs = Map.of();

        double score = 10;
        double confidence = 0.40;
        List<String> evidence = new ArrayList<>();
        evidence.add("คะแนนตั้งต้น 10 จาก 100");

        double amount = num(attrs.get("amount"));
        if (amount > 0) {
            if (amount >= 200_000) { score += 35; confidence += 0.15; evidence.add("ยอดธุรกรรมสูงกว่า 200,000 บาท (+35)"); }
            else if (amount >= 50_000) { score += 22; confidence += 0.10; evidence.add("ยอดธุรกรรมสูงกว่า 50,000 บาท (+22)"); }
            else if (amount >= 10_000) { score += 10; evidence.add("ยอดธุรกรรมสูงกว่า 10,000 บาท (+10)"); }
        }

        String channel = str(attrs.get("channel"));
        if ("unknown".equalsIgnoreCase(channel)) { score += 8; evidence.add("ช่องทางธุรกรรมไม่ทราบที่มา (+8)"); }
        if ("mobile".equalsIgnoreCase(channel) && amount > 50_000) { score += 6; evidence.add("ยอดสูงผ่านโมบายแบงก์กิ้ง (+6)"); }

        String txnStatus = str(attrs.get("transactionStatus"));
        if ("failed".equalsIgnoreCase(txnStatus)) { score += 5; evidence.add("ธุรกรรมถูกปฏิเสธหรือไม่สำเร็จ (+5)"); }

        // Threat-intel match flag set by RuleEngine enrichment
        if (bool(attrs.get("threatMatched"))) {
            score += 25;
            confidence += 0.20;
            evidence.add("พบ IP หรือกระเป๋าเงินในรายการเฝ้าระวัง (+25)");
        }

        // Anomaly score (0-1) provided by the ML engine if any
        double anomaly = num(attrs.get("anomalyScore"));
        if (anomaly > 0) {
            score += anomaly * 25;
            confidence += anomaly * 0.15;
            evidence.add("คะแนนความผิดปกติจากแหล่งข้อมูล " + BigDecimal.valueOf(anomaly).setScale(2, RoundingMode.HALF_UP) + " (+" + BigDecimal.valueOf(anomaly * 25).setScale(1, RoundingMode.HALF_UP) + ")");
        }

        score = Math.min(100, Math.max(0, score));
        confidence = Math.min(0.98, Math.max(0.10, confidence));

        String level;
        if (score >= 85) level = "CRITICAL";
        else if (score >= 70) level = "HIGH";
        else if (score >= 40) level = "MEDIUM";
        else level = "LOW";

        return new RiskResult(BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP),
                level, BigDecimal.valueOf(confidence).setScale(2, RoundingMode.HALF_UP), List.copyOf(evidence));
    }

    private static double num(Object o) {
        if (o == null) return 0;
        try { return Double.parseDouble(String.valueOf(o)); } catch (Exception e) { return 0; }
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static boolean bool(Object o) {
        if (o == null) return false;
        return Boolean.parseBoolean(String.valueOf(o));
    }

    public record RiskResult(BigDecimal score, String level, BigDecimal confidence, List<String> evidence) {}
}
