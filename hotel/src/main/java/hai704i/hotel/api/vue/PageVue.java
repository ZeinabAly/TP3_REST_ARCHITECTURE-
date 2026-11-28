package hai704i.hotel.api.vue;

import java.util.List;
import java.util.Map;

/**
 Enveloppe de collection. Une liste JSON " nue " ne peut pas recevoir de champs
 supplémentaires sans casser les clients ; l'enveloppe coûte trois champs et garde la porte
 ouverte (pagination, liens, plus tard filtres appliqués...).
 */
public record PageVue<T>(List<T> elements, int page, int taille, long total, Map<String, LienVue> liens) { }
