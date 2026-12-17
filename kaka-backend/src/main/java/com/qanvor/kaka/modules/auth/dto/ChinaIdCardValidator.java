package com.qanvor.kaka.modules.auth.dto;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;

/** 中国 18 位身份证号校验：地区码、出生日期、顺序码与 ISO 7064:1983 MOD 11-2 校验位。 */
public class ChinaIdCardValidator implements ConstraintValidator<ChinaIdCard, String> {

    private static final int[] WEIGHTS = {7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2};
    private static final char[] CHECK_CODES = {'1', '0', 'X', '9', '8', '7', '6', '5', '4', '3', '2'};
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("uuuuMMdd").withResolverStyle(ResolverStyle.STRICT);

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return isValid(value);
    }

    public static boolean isValid(String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        String id = value.trim().toUpperCase();
        if (!id.matches("\\d{17}[0-9X]")) {
            return false;
        }
        String province = id.substring(0, 2);
        if (!isValidProvince(province)) {
            return false;
        }
        try {
            LocalDate.parse(id.substring(6, 14), DATE_FORMATTER);
        } catch (Exception e) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 17; i++) {
            sum += (id.charAt(i) - '0') * WEIGHTS[i];
        }
        return CHECK_CODES[sum % 11] == id.charAt(17);
    }

    private static boolean isValidProvince(String code) {
        return java.util.Arrays.asList(
                "11", "12", "13", "14", "15",
                "21", "22", "23",
                "31", "32", "33", "34", "35", "36", "37",
                "41", "42", "43", "44", "45", "46",
                "50", "51", "52", "53", "54",
                "61", "62", "63", "64", "65",
                "71", "81", "82").contains(code);
    }
}
