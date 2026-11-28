package hai704i.agence.service;

import hai704i.agence.service.Modele.Nature;

/**
 Les fautes que la PASSERELLE (port vers un hôtel) peut lever, dans le vocabulaire de l'agence.
 Aucune n'est une exception de Spring : le métier ne connaît pas le framework de transport.
 */
public abstract class ErreurHotel extends RuntimeException {

    protected ErreurHotel(String message, Throwable cause) {
        super(message, cause);
    }

    /** L'hôtel a répondu 4xx. */
    public static final class Refus extends ErreurHotel {
        private final int statut;
        private final String detail;

        public Refus(int statut, String detail) {
            super("l'hôtel a répondu " + statut + " : " + detail, null);
            this.statut = statut;
            this.detail = detail;
        }

        public int statut() { return statut; }

        public String detail() { return detail; }
    }

    /** L'hôtel n'a pas pu répondre correctement : on en garde la NATURE, pas une exception de bibliothèque. */
    public static final class Panne extends ErreurHotel {
        private final Nature nature;

        public Panne(Nature nature, String detail, Throwable cause) {
            super(detail, cause);
            this.nature = nature;
        }

        public Nature nature() { return nature; }
    }
}
