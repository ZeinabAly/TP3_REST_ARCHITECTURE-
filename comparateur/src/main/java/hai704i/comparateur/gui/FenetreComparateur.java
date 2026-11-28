package hai704i.comparateur.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.swing.DefaultComboBoxModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.AbstractTableModel;

import hai704i.comparateur.service.Comparateur;
import hai704i.comparateur.service.ErreurAgence.AucuneAgence;
import hai704i.comparateur.service.ErreurAgence.Panne;
import hai704i.comparateur.service.ErreurAgence.Refus;
import hai704i.comparateur.service.Modele.Client;
import hai704i.comparateur.service.Modele.Comparaison;
import hai704i.comparateur.service.Modele.Critere;
import hai704i.comparateur.service.Modele.Ecriture;
import hai704i.comparateur.service.Modele.Lecture;
import hai704i.comparateur.service.Modele.OffreAgence;
import hai704i.comparateur.service.Modele.OffreComparee;
import hai704i.comparateur.service.Modele.Photo;
import hai704i.comparateur.service.Modele.Proposition;
import hai704i.comparateur.service.Modele.Reservation;

/**
 * L'interface graphique (bonus F) : le MÊME parcours que la console (chercher, réserver, retrouver, modifier,
 * annuler, consulter), avec le MÊME {@link Comparateur}.
 *
 * <p><b>Règle du bonus : aucun gestionnaire d'événement ne fait d'appel réseau.</b> Ce fichier n'importe aucune
 * classe de transport ni de la couche client ; un test (GuiSansHttpTest) le vérifie sur les sources. Chaque action
 * appelle une méthode du comparateur, via {@link ArrierePlan} (hors du fil graphique, pour que la fenêtre ne gèle
 * pas pendant un appel lent).
 *
 * <p>Les boutons « Modifier » et « Annuler » ne s'activent que si l'agence a PROPOSÉ ces actions pour la réservation
 * lue (hypermédia, bonus E) : l'interface ne recopie pas la règle « une réservation annulée n'est plus modifiable ».
 */
public class FenetreComparateur extends JFrame {

    private final Comparateur comparateur;

    // --- onglet « Chercher et réserver »
    private final JTextField ville = new JTextField(12);
    private final JTextField du = new JTextField(10);
    private final JTextField au = new JTextField(10);
    private final JSpinner personnes = new JSpinner(new SpinnerNumberModel(1, 1, 20, 1));
    private final ModeleOffres modele = new ModeleOffres();
    private final JTable table = new JTable(modele);
    private final JTextArea incidents = new JTextArea(3, 40);
    private final JButton detailler = new JButton("Détails et photo");
    private final JButton reserver = new JButton("Réserver");

    // --- onglet « Ma réservation »
    private final JTextField reference = new JTextField(28);
    private final JTextArea resultat = new JTextArea(10, 50);
    private final JButton modifier = new JButton("Modifier");
    private final JButton annuler = new JButton("Annuler la réservation");
    private Lecture courante;

    public FenetreComparateur(Comparateur comparateur) {
        super("Comparateur de chambres d'hôtel");
        this.comparateur = comparateur;
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JTabbedPane onglets = new JTabbedPane();
        onglets.addTab("Chercher et réserver", ongletRecherche());
        onglets.addTab("Ma réservation", ongletReservation());
        add(onglets);
        setMinimumSize(new Dimension(900, 520));
        pack();
        setLocationRelativeTo(null);
    }

    // =====================================================================================================
    // Recherche
    // =====================================================================================================

    private JPanel ongletRecherche() {
        JPanel haut = new JPanel(new FlowLayout(FlowLayout.LEFT));
        haut.add(new JLabel("Ville"));
        haut.add(ville);
        haut.add(new JLabel("Du (AAAA-MM-JJ)"));
        haut.add(du);
        haut.add(new JLabel("Au"));
        haut.add(au);
        haut.add(new JLabel("Personnes"));
        haut.add(personnes);
        JButton chercher = new JButton("Rechercher");
        chercher.addActionListener(e -> rechercher());
        haut.add(chercher);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        incidents.setEditable(false);
        incidents.setLineWrap(true);
        incidents.setWrapStyleWord(true);
        incidents.setBorder(javax.swing.BorderFactory.createTitledBorder("Agences qui n'ont pas répondu"));

        detailler.setEnabled(false);
        reserver.setEnabled(false);
        detailler.addActionListener(e -> detailler());
        reserver.addActionListener(e -> reserver());
        table.getSelectionModel().addListSelectionListener(e -> {
            boolean choix = table.getSelectedRow() >= 0;
            detailler.setEnabled(choix);
            reserver.setEnabled(choix);
        });

        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        boutons.add(detailler);
        boutons.add(reserver);
        JPanel bas = new JPanel(new BorderLayout());
        bas.add(new JScrollPane(incidents), BorderLayout.CENTER);
        bas.add(boutons, BorderLayout.SOUTH);

        JPanel p = new JPanel(new BorderLayout());
        p.add(haut, BorderLayout.NORTH);
        p.add(new JScrollPane(table), BorderLayout.CENTER);
        p.add(bas, BorderLayout.SOUTH);
        return p;
    }

    private void rechercher() {
        Critere critere;
        try {
            critere = new Critere(
                    ville.getText().isBlank() ? null : ville.getText().trim(),
                    du.getText().isBlank() ? null : LocalDate.parse(du.getText().trim()),
                    au.getText().isBlank() ? null : LocalDate.parse(au.getText().trim()),
                    (Integer) personnes.getValue());
        } catch (DateTimeParseException e) {
            message("Date invalide : écrivez AAAA-MM-JJ (par exemple 2027-01-04) ou laissez vide.");
            return;
        }
        ArrierePlan.executer(this, () -> comparateur.comparer(critere), this::afficher, this::echec);
    }

    private void afficher(Comparaison c) {
        modele.remplacer(c.offres());
        StringBuilder sb = new StringBuilder();
        c.incidents().forEach(i -> sb.append("• ").append(Libelles.incident(i)).append('\n'));
        incidents.setText(sb.length() == 0 ? "Toutes les agences ont répondu." : "Résultat incomplet :\n" + sb);
        if (c.offres().isEmpty()) {
            message("Aucune chambre ne correspond.");
        }
    }

    // =====================================================================================================
    // Détails : on RELIT chez chaque agence (prix et disponibilité d'aujourd'hui) et on montre la photo
    // =====================================================================================================

    private record Detail(String texte, byte[] photo) { }

    private void detailler() {
        OffreComparee offre = modele.ligne(table.getSelectedRow());
        if (offre == null) {
            return;
        }
        ArrierePlan.executer(this, () -> {
            StringBuilder sb = new StringBuilder();
            sb.append(offre.hotelNom()).append(" (").append(offre.ville()).append("), chambre ").append(offre.chambre())
                    .append(", du ").append(offre.debut()).append(" au ").append(offre.fin()).append("\n\n");
            byte[] photo = null;
            for (Proposition p : offre.propositions()) {
                try {
                    OffreAgence o = comparateur.consulter(p);
                    sb.append(p.agence()).append(" : ").append(Libelles.prix(o.prix()))
                            .append(o.disponible() ? ", disponible" : ", PLUS DISPONIBLE").append('\n');
                    if (photo == null) {
                        Photo ph = comparateur.photo(p);
                        photo = ph.octets();
                    }
                } catch (Refus r) {
                    sb.append(p.agence()).append(" : ").append(Libelles.motif(r)).append('\n');
                } catch (Panne e) {
                    sb.append(p.agence()).append(" : ").append(Libelles.panne(e)).append('\n');
                }
            }
            return new Detail(sb.toString(), photo);
        }, d -> {
            JPanel p = new JPanel(new BorderLayout(8, 8));
            JTextArea t = new JTextArea(d.texte());
            t.setEditable(false);
            p.add(t, BorderLayout.CENTER);
            if (d.photo() != null) {
                p.add(new JLabel(new ImageIcon(d.photo())), BorderLayout.EAST);
            }
            JOptionPane.showMessageDialog(this, p, "Détails de la chambre", JOptionPane.PLAIN_MESSAGE);
        }, this::echec);
    }

    // =====================================================================================================
    // Réserver : UNE clé d'idempotence par intention de réserver, réutilisée à chaque nouvelle tentative
    // =====================================================================================================

    private void reserver() {
        OffreComparee offre = modele.ligne(table.getSelectedRow());
        if (offre == null) {
            return;
        }
        JComboBox<Proposition> agences = new JComboBox<>(new DefaultComboBoxModel<>(
                offre.propositions().toArray(new Proposition[0])));
        agences.setRenderer((liste, valeur, index, choisi, focus) ->
                new JLabel(valeur.agence() + " : " + Libelles.prix(valeur.prix())));
        JTextField nom = new JTextField(20);
        JTextField courriel = new JTextField(20);
        JSpinner nombre = new JSpinner(new SpinnerNumberModel(1, 1, Math.max(1, offre.capacite()), 1));

        JPanel formulaire = new JPanel(new GridLayout(0, 2, 6, 6));
        formulaire.add(new JLabel("Agence"));
        formulaire.add(agences);
        formulaire.add(new JLabel("Nom du voyageur"));
        formulaire.add(nom);
        formulaire.add(new JLabel("Courriel"));
        formulaire.add(courriel);
        formulaire.add(new JLabel("Personnes (max " + offre.capacite() + ")"));
        formulaire.add(nombre);
        int rep = JOptionPane.showConfirmDialog(this, formulaire,
                "Réserver " + offre.hotelNom() + ", chambre " + offre.chambre(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (rep != JOptionPane.OK_OPTION) {
            return;
        }
        if (nom.getText().isBlank() || courriel.getText().isBlank()) {
            message("Le nom et le courriel sont obligatoires.");
            return;
        }
        String cle = UUID.randomUUID().toString();
        tenter((Proposition) agences.getSelectedItem(), new Client(nom.getText().trim(), courriel.getText().trim()),
                (Integer) nombre.getValue(), cle);
    }

    private void tenter(Proposition choisie, Client client, int nombre, String cle) {
        ArrierePlan.executer(this, () -> comparateur.reserver(choisie, client, nombre, cle), (Ecriture e) -> {
            message((e.rejeu() ? "Cette réservation existait déjà : reconnue, aucun doublon.\n" : "Réservation confirmée.\n")
                    + "Référence : " + e.reservation().reference());
            reference.setText(e.reservation().reference());
        }, ex -> {
            if (ex instanceof Panne p) {
                // Issue INCERTAINE : la réservation a peut-être été faite. Réessayer avec la MÊME clé est sans danger.
                int r = JOptionPane.showConfirmDialog(this,
                        Libelles.panne(p) + "\nLa réservation a PEUT-ÊTRE été enregistrée.\n"
                                + "Réessayer ? (même clé : aucun doublon possible)",
                        "Réponse perdue", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (r == JOptionPane.YES_OPTION) {
                    tenter(choisie, client, nombre, cle);
                }
            } else {
                echec(ex);
            }
        });
    }

    // =====================================================================================================
    // Ma réservation
    // =====================================================================================================

    private JPanel ongletReservation() {
        JPanel haut = new JPanel(new FlowLayout(FlowLayout.LEFT));
        haut.add(new JLabel("Référence"));
        haut.add(reference);
        JButton retrouver = new JButton("Retrouver");
        retrouver.addActionListener(e -> retrouver());
        haut.add(retrouver);

        resultat.setEditable(false);
        modifier.setEnabled(false);
        annuler.setEnabled(false);
        modifier.addActionListener(e -> modifier());
        annuler.addActionListener(e -> annuler());
        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        boutons.add(modifier);
        boutons.add(annuler);

        JPanel p = new JPanel(new BorderLayout());
        p.add(haut, BorderLayout.NORTH);
        p.add(new JScrollPane(resultat), BorderLayout.CENTER);
        p.add(boutons, BorderLayout.SOUTH);
        return p;
    }

    private void retrouver() {
        String ref = reference.getText().trim();
        if (ref.isEmpty()) {
            message("Saisissez une référence (ex. AG-01/soleil:R-3F9A12BC).");
            return;
        }
        ArrierePlan.executer(this, () -> comparateur.retrouver(ref), this::montrer, ex -> {
            courante = null;
            modifier.setEnabled(false);
            annuler.setEnabled(false);
            echec(ex);
        });
    }

    private void montrer(Lecture l) {
        courante = l;
        Reservation r = l.reservation();
        Set<String> actions = l.actions();
        resultat.setText("Référence : " + r.reference() + "\nStatut : " + r.statut()
                + "\nVoyageur : " + r.client().nom() + " <" + r.client().courriel() + ">"
                + "\nPersonnes : " + r.personnes() + "\nOffre : " + r.offreId()
                + "\n\nActions possibles : " + (actions.isEmpty() ? "aucune" : String.join(", ", actions)));
        // Les boutons suivent ce que l'AGENCE propose, pas une règle écrite ici.
        modifier.setEnabled(actions.contains("modifier"));
        annuler.setEnabled(actions.contains("annuler"));
    }

    private void modifier() {
        if (courante == null) {
            return;
        }
        Lecture lue = courante;
        JTextField nom = new JTextField(lue.reservation().client().nom(), 20);
        JTextField courriel = new JTextField(lue.reservation().client().courriel(), 20);
        JSpinner nombre = new JSpinner(new SpinnerNumberModel(lue.reservation().personnes(), 1, 20, 1));
        JPanel f = new JPanel(new GridLayout(0, 2, 6, 6));
        f.add(new JLabel("Nom"));
        f.add(nom);
        f.add(new JLabel("Courriel"));
        f.add(courriel);
        f.add(new JLabel("Personnes"));
        f.add(nombre);
        if (JOptionPane.showConfirmDialog(this, f, "Modifier la réservation", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        Client client = new Client(nom.getText().trim(), courriel.getText().trim());
        // La modification est conditionnée à la version qu'on vient de LIRE (If-Match, via l'étiquette de la lecture).
        ArrierePlan.executer(this,
                () -> comparateur.modifier(lue.reservation().reference(), client, (Integer) nombre.getValue(), lue.etag()),
                (Ecriture e) -> {
                    message("Réservation modifiée.");
                    retrouver();
                }, this::echec);
    }

    private void annuler() {
        if (courante == null) {
            return;
        }
        String ref = courante.reservation().reference();
        if (JOptionPane.showConfirmDialog(this, "Annuler la réservation " + ref + " ?", "Confirmation",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        ArrierePlan.executer(this, () -> {
            comparateur.annuler(ref);
            return Boolean.TRUE;
        }, ok -> {
            message("Réservation annulée.");
            retrouver();
        }, this::echec);
    }

    // =====================================================================================================
    // Erreurs et table
    // =====================================================================================================

    private void echec(Exception e) {
        if (e instanceof AucuneAgence a) {
            StringBuilder sb = new StringBuilder("Aucune agence n'a pu répondre :\n");
            a.incidents().forEach(i -> sb.append("• ").append(Libelles.incident(i)).append('\n'));
            message(sb.toString());
        } else if (e instanceof Refus r) {
            message(Libelles.motif(r));
        } else if (e instanceof Panne p) {
            message(Libelles.panne(p));
        } else {
            message("Erreur inattendue : " + e);
        }
    }

    private void message(String texte) {
        JOptionPane.showMessageDialog(this, texte);
    }

    /** Le modèle de la table : une ligne par chambre, avec son meilleur prix. */
    private static final class ModeleOffres extends AbstractTableModel {

        private static final String[] COLONNES = {"Hôtel", "Ville", "Étoiles", "Chambre", "Pers.", "Période",
                "Meilleur prix", "Agence", "Agences"};

        private List<OffreComparee> lignes = new ArrayList<>();

        void remplacer(List<OffreComparee> nouvelles) {
            lignes = new ArrayList<>(nouvelles);
            fireTableDataChanged();
        }

        OffreComparee ligne(int i) {
            return i >= 0 && i < lignes.size() ? lignes.get(i) : null;
        }

        @Override public int getRowCount() { return lignes.size(); }

        @Override public int getColumnCount() { return COLONNES.length; }

        @Override public String getColumnName(int c) { return COLONNES[c]; }

        @Override
        public Object getValueAt(int r, int c) {
            OffreComparee o = lignes.get(r);
            switch (c) {
                case 0: return o.hotelNom();
                case 1: return o.ville();
                case 2: return "★".repeat(o.etoiles());
                case 3: return o.chambre();
                case 4: return o.capacite();
                case 5: return o.debut() + " → " + o.fin();
                case 6: return Libelles.prix(o.meilleure().prix());
                case 7: return o.meilleure().agence();
                default: return o.propositions().size();
            }
        }
    }
}
