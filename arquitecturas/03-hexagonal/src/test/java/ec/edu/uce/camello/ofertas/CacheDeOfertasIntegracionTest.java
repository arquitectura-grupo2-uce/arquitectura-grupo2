package ec.edu.uce.camello.ofertas;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import ec.edu.uce.camello.CamelloApplication;
import ec.edu.uce.camello.cuentas.ArchivoDeFoto;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.pruebas.PruebaConDatos;

class CacheDeOfertasIntegracionTest extends PruebaConDatos {

    @Autowired
    private OfertaServicio servicio;

    @Test
    void cacheaPublicadasEnRedisYSeInvalidaAlPublicarCerrarReabrirOCambiarFoto() throws Exception {
        long negocio = crearNegocio("Cafetería Central", "La Gasca");
        long ofertaId = crearOferta(negocio, "Página web", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web");

        List<Oferta> primera = servicio.consultarPublicadas();
        assertThat(primera).hasSize(1);
        assertThat(redis.hasKey(CacheDeOfertas.CLAVE_PUBLICADAS)).isTrue();
        assertThat(redis.getExpire(CacheDeOfertas.CLAVE_PUBLICADAS)).isBetween(1L, 30L);

        // Si se borra directo en Mongo sin invalidar, sigue respondiendo desde caché hasta invalidar.
        cerrarOfertaEnBase(ofertaId);
        // Nota: cerrarOfertaEnBase invalida, así que repoblamos para probar el hit y luego invalidaciones reales.
        List<Oferta> vacia = servicio.consultarPublicadas();
        assertThat(vacia).isEmpty();
        assertThat(redis.hasKey(CacheDeOfertas.CLAVE_PUBLICADAS)).isTrue();

        servicio.reabrirOferta(ofertaId);
        assertThat(redis.hasKey(CacheDeOfertas.CLAVE_PUBLICADAS)).isFalse();
        assertThat(servicio.consultarPublicadas()).hasSize(1);

        servicio.cerrarOferta(ofertaId);
        assertThat(redis.hasKey(CacheDeOfertas.CLAVE_PUBLICADAS)).isFalse();
        assertThat(servicio.consultarPublicadas()).isEmpty();

        servicio.reabrirOferta(ofertaId);
        servicio.consultarPublicadas();
        assertThat(redis.hasKey(CacheDeOfertas.CLAVE_PUBLICADAS)).isTrue();

        BufferedImage img = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(img, "png", bytes);
        servicio.guardarFoto(negocio, ofertaId, new ArchivoDeFoto("image/png", bytes.size(), bytes.toByteArray()));
        assertThat(redis.hasKey(CacheDeOfertas.CLAVE_PUBLICADAS)).isFalse();

        servicio.consultarPublicadas();
        assertThat(redis.hasKey(CacheDeOfertas.CLAVE_PUBLICADAS)).isTrue();

        servicio.publicar(negocio, new OfertaNueva(
                "Inventario de bodega",
                "Contar productos del local durante la mañana.",
                List.of("Contar cajas"),
                "INVENTARIO",
                List.of("Excel"),
                new TurnoNuevo("SEMANAL", "JUEVES", null, "09:00", "12:00"),
                BigDecimal.valueOf(18),
                "EFECTIVO"));
        assertThat(redis.hasKey(CacheDeOfertas.CLAVE_PUBLICADAS)).isFalse();
    }

    @Test
    void conLaCacheLlenaUnCambioDeNombreYBarrioDelLocalSeVeSinEsperarElTTL() {
        long negocio = crearNegocio("Cafetería Central", "La Gasca");
        crearOferta(negocio, "Página web", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web");

        servicio.consultarPublicadas();
        assertThat(redis.hasKey(CacheDeOfertas.CLAVE_PUBLICADAS)).isTrue();

        // El negocio cambia nombre y barrio en PostgreSQL mientras la caché sigue llena.
        jdbcTemplate.update(
                "UPDATE negocio SET nombre = ?, barrio = ? WHERE cuenta_id = ?",
                "Cafetería El Sabor", "La Mariscal", negocio);

        List<Oferta> actualizadas = servicio.consultarPublicadas();
        assertThat(actualizadas).hasSize(1);
        assertThat(actualizadas.get(0).nombreNegocio()).isEqualTo("Cafetería El Sabor");
        assertThat(actualizadas.get(0).barrio()).isEqualTo("La Mariscal");
    }

    @Test
    void siLaCacheTieneDatosCorruptosLeeDesdeMongoSinFallar() {
        long negocio = crearNegocio("Cafetería Central", "La Gasca");
        crearOferta(negocio, "Página web", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web");

        redis.opsForValue().set(CacheDeOfertas.CLAVE_PUBLICADAS, "{json-corrupto");

        List<Oferta> ofertas = servicio.consultarPublicadas();
        assertThat(ofertas).hasSize(1);
    }
}
