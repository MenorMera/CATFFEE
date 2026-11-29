package prueba;

import java.sql.Connection;

public class PruebaConexionBD {
    public static void main(String[] args) {
        Connection c = catffee.util.ConexionBD.obtenerConexion();
        if (c != null) {
            System.out.println("Conexión OK");
            try {
                c.close();
            } catch (Exception e) {
                System.err.println("Error al cerrar: " + e.getMessage());
            }
        } else {
            System.out.println("Falló la conexión");
        }
    }
}