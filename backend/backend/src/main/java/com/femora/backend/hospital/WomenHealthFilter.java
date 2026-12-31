package com.femora.backend.hospital;

import java.util.List;
import java.util.regex.Pattern;

/** Map metadata suggests services but cannot confirm department availability. */
final class WomenHealthFilter {
    static final String TERMS = "gyn|obstet|matern|prenatal|antenatal|pregnan|midwi|lactation|fertil|ivf|"
            + "women|woman|ladies|mother|birth|mahila|prasuti|matru|janani|ob[ /-]?gyn|"
            + "સ્ત્રી|મહિલા|પ્રસૂતિ|માતૃત્વ|महिला|प्रसूति|स्त्री रोग";
    private static final Pattern WOMEN = Pattern.compile(TERMS, Pattern.CASE_INSENSITIVE);

    private WomenHealthFilter() {}

    static boolean matches(String name, String specialties) {
        return WOMEN.matcher(name + " " + specialties).find();
    }

    static List<OsmClient.Facility> apply(List<OsmClient.Facility> all) {
        return all.stream().filter(f -> "Hospital".equals(f.type())
                || matches(f.name(), f.specialties())).toList();
    }
}
