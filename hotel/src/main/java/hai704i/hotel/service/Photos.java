package hai704i.hotel.service;

/** La photo d'une chambre : une interface, pour pouvoir plus tard servir de vraies images. */
public interface Photos {

    /** Les octets JPEG et leur ETag (empreinte du contenu : il change si l'image change). */
    Photo deLaChambre(String numeroChambre);

    record Photo(byte[] octets, String type, String etag) { }
}
