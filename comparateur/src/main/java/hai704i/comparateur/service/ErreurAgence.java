package hai704i.comparateur.service;

import hai704i.comparateur.service.Modele.Nature;

/**
  Les fautes que la passerelle vers une agence peut lever, dans le vocabulaire du comparateur : AUCUN code
  de statut HTTP n'apparaît ici. C'est la couche client qui traduit les statuts en Raison ;
  la CLI et l'interface graphique ne connaissent que ces deux fautes.
 */
public abstract class ErreurAgence extends RuntimeException {

    protected ErreurAgence(String message, Throwable cause) {
        super(message, cause);
    }

    /** Pourquoi l'agence refuse (traduction des 404, 409, 412, 422/400 et 428 par la couche client). */
    public enum Raison {
        INTROUVABLE,
        CONFLIT,
        VERSION_PERIMEE,
        CONDITION_MANQUANTE,
        DONNEES_REFUSEES
    }

    public static final class Refus extends ErreurAgence {
        private final Raison raison;

        public Refus(Raison raison, String detail) {
            super(detail, null);
            this.raison = raison;
        }

        public Raison raison() { return raison; }
    }

    public static final class Panne extends ErreurAgence {
        private final Nature nature;

        public Panne(Nature nature, String detail, Throwable cause) {
            super(detail, cause);
            this.nature = nature;
        }

        public Nature nature() { return nature; }
    }

    /** Aucune agence n'a répondu à une comparaison : l'erreur est globale, et elle nomme chaque incident. */
    public static final class AucuneAgence extends RuntimeException {
        private final java.util.List<Modele.Incident> incidents;

        public AucuneAgence(java.util.List<Modele.Incident> incidents) {
            super("aucune des " + incidents.size() + " agences n'a pu répondre");
            this.incidents = java.util.List.copyOf(incidents);
        }

        public java.util.List<Modele.Incident> incidents() { return incidents; }
    }
}
