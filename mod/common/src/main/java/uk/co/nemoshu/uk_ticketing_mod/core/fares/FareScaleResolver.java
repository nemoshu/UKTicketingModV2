package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class FareScaleResolver {
    public FareScaleResolution resolve(FareDataIndex index, GeneratedRouteCandidate candidate) {
        return resolve(index, candidate.tariffAttributes(), candidate.pathSignature());
    }

    public FareScaleResolution resolve(FareDataIndex index, FareRouteCandidate candidate) {
        if (candidate.fareScale() != null) {
            return new FareScaleResolution(candidate.fareScale(), "EXPLICIT_CANDIDATE");
        }
        return resolve(index, candidate.tariffAttributes(), candidate.pathSignature());
    }

    private FareScaleResolution resolve(FareDataIndex index, Set<String> tariffAttributes, String routeIdentity) {
        return resolveRules(index.fareScaleRulesByPriority(), tariffAttributes, routeIdentity);
    }

    static FareScaleResolution resolveRules(
            List<FareScaleRule> rulesByPriority,
            Set<String> tariffAttributes,
            String routeIdentity
    ) {
        List<FareScaleRule> matches = new ArrayList<>();
        Integer matchedPriority = null;
        for (FareScaleRule rule : rulesByPriority) {
            if (!matches(rule, tariffAttributes)) {
                continue;
            }
            if (matchedPriority == null) {
                matchedPriority = rule.priority();
                matches.add(rule);
                continue;
            }
            if (rule.priority() == matchedPriority) {
                matches.add(rule);
                continue;
            }
            break;
        }
        if (matches.isEmpty()) {
            throw new SnapshotValidationException("no fare scale rule matches route " + routeIdentity);
        }
        if (matches.size() > 1) {
            throw new SnapshotValidationException("fare scale rules tie at priority " + matchedPriority + " for route " + routeIdentity);
        }
        FareScaleRule match = matches.get(0);
        return new FareScaleResolution(match.fareScale(), match.id());
    }

    private static boolean matches(FareScaleRule rule, Set<String> tariffAttributes) {
        if (!tariffAttributes.containsAll(rule.requiredAllAttributes())) {
            return false;
        }
        if (!rule.requiredAnyAttributes().isEmpty()) {
            boolean matchedAny = false;
            for (String attribute : rule.requiredAnyAttributes()) {
                if (tariffAttributes.contains(attribute)) {
                    matchedAny = true;
                    break;
                }
            }
            if (!matchedAny) {
                return false;
            }
        }
        return rule.permittedAttributes().containsAll(tariffAttributes);
    }
}
