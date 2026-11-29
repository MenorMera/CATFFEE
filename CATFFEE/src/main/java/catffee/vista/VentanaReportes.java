package catffee.vista;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.border.Border;

/**
 * Ventana de reportes CATFFEE.
 * La interfaz se construye aquí mismo para que el módulo requiera únicamente
 * tres archivos Java y no dependa de un formulario .form adicional.
 */
public class VentanaReportes extends JFrame {

    private static final Color FONDO = new Color(244, 247, 250);
    private static final Color BLANCO = Color.WHITE;
    private static final Color AZUL_OSCURO = new Color(25, 42, 65);
    private static final Color TEXTO = new Color(43, 55, 70);
    private static final Color TEXTO_SECUNDARIO = new Color(111, 124, 140);
    private static final Color ACENTO = new Color(20, 132, 122);
    private static final Color BORDE = new Color(223, 229, 235);

    // Componentes públicos usados por ControladorReportes.
    public final JLabel lbl = new JLabel("Reportes del negocio");
    public final JComboBox<String> cmbTipoReporte = new JComboBox<String>(new String[]{
        "Ventas", "Compras y costos", "Inventario y consumo"
    });
    public final JComboBox<String> cmbFiltroPeriodo = new JComboBox<String>(new String[]{
        "Mes actual", "Historial completo", "Por año", "Por mes", "Por día"
    });
    public final JSpinner spnAnio = new JSpinner(new SpinnerNumberModel(
            Integer.valueOf(java.time.LocalDate.now().getYear()), Integer.valueOf(1900),
            Integer.valueOf(3000), Integer.valueOf(1)));
    public final JComboBox<String> cmbMes = new JComboBox<String>(new String[]{
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    });
    public final JSpinner spnDia = new JSpinner(new SpinnerNumberModel(
            Integer.valueOf(java.time.LocalDate.now().getDayOfMonth()), Integer.valueOf(1),
            Integer.valueOf(31), Integer.valueOf(1)));

    public final JLabel lblAnio = new JLabel("Año");
    public final JLabel lblMes = new JLabel("Mes");
    public final JLabel lblDia = new JLabel("Día");
    public final JLabel lblEstado = new JLabel("Listo para consultar");

    public final JTextArea txtReporte = new JTextArea();
    public final JScrollPane jScrollPane1 = new JScrollPane(txtReporte);
    public final JButton btnGenerar = new JButton("Generar reporte");
    public final JButton btnCargar = new JButton("Actualizar");
    public final JButton btnCancelar = new JButton("Volver");

    public VentanaReportes() {
        super("CATFFEE | Reportes");
        construirInterfaz();
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(900, 620));
        setPreferredSize(new Dimension(1120, 760));
        pack();
        setLocationRelativeTo(null);
    }

    private void construirInterfaz() {
        JPanel principal = new JPanel(new BorderLayout(0, 16));
        principal.setBackground(FONDO);
        principal.setBorder(BorderFactory.createEmptyBorder(22, 24, 20, 24));

        principal.add(crearPanelResultado(), BorderLayout.CENTER);

        JPanel zonaSuperior = new JPanel(new BorderLayout(0, 14));
        zonaSuperior.setOpaque(false);
        zonaSuperior.add(crearCabecera(), BorderLayout.NORTH);
        zonaSuperior.add(crearPanelFiltros(), BorderLayout.CENTER);
        principal.add(zonaSuperior, BorderLayout.NORTH);
        principal.add(crearPanelAcciones(), BorderLayout.SOUTH);

        setContentPane(principal);
        getRootPane().setDefaultButton(btnGenerar);
    }

    private JPanel crearCabecera() {
        JPanel cabecera = new JPanel(new BorderLayout(12, 6));
        cabecera.setBackground(AZUL_OSCURO);
        cabecera.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        lbl.setForeground(BLANCO);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 25));

        JLabel subtitulo = new JLabel("Consulta y consolida la actividad de tu cafetería");
        subtitulo.setForeground(new Color(205, 217, 230));
        subtitulo.setFont(new Font("Segoe UI", Font.PLAIN, 13));

        JPanel textos = new JPanel(new GridLayout(0, 1, 0, 5));
        textos.setOpaque(false);
        textos.add(lbl);
        textos.add(subtitulo);

        JLabel marca = new JLabel("CATFFEE", SwingConstants.RIGHT);
        marca.setForeground(new Color(142, 211, 202));
        marca.setFont(new Font("Segoe UI", Font.BOLD, 14));

        cabecera.add(textos, BorderLayout.CENTER);
        cabecera.add(marca, BorderLayout.EAST);
        return cabecera;
    }

    private JPanel crearPanelFiltros() {
        JPanel tarjeta = crearTarjeta();
        tarjeta.setLayout(new BorderLayout(0, 12));

        JLabel titulo = new JLabel("Configurar reporte");
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 16));
        titulo.setForeground(TEXTO);
        tarjeta.add(titulo, BorderLayout.NORTH);

        prepararCombo(cmbTipoReporte, 220);
        prepararCombo(cmbFiltroPeriodo, 175);
        prepararCombo(cmbMes, 145);
        prepararSpinner(spnAnio, 100);
        prepararSpinner(spnDia, 85);

        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 18, 2));
        fila.setOpaque(false);
        fila.add(grupo("Tipo de reporte", cmbTipoReporte));
        fila.add(grupo("Período", cmbFiltroPeriodo));
        fila.add(grupo(lblAnio.getText(), spnAnio, lblAnio));
        fila.add(grupo(lblMes.getText(), cmbMes, lblMes));
        fila.add(grupo(lblDia.getText(), spnDia, lblDia));
        tarjeta.add(fila, BorderLayout.CENTER);
        return tarjeta;
    }

    private JPanel crearPanelResultado() {
        JPanel tarjeta = crearTarjeta();
        tarjeta.setLayout(new BorderLayout(0, 12));

        JPanel encabezado = new JPanel(new BorderLayout());
        encabezado.setOpaque(false);
        JLabel titulo = new JLabel("Resultado del reporte");
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 16));
        titulo.setForeground(TEXTO);
        lblEstado.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblEstado.setForeground(TEXTO_SECUNDARIO);
        encabezado.add(titulo, BorderLayout.WEST);
        encabezado.add(lblEstado, BorderLayout.EAST);

        txtReporte.setEditable(false);
        txtReporte.setFocusable(true);
        txtReporte.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        txtReporte.setForeground(new Color(47, 59, 73));
        txtReporte.setBackground(new Color(252, 253, 254));
        txtReporte.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        txtReporte.setLineWrap(false);
        txtReporte.setTabSize(4);

        jScrollPane1.setBorder(BorderFactory.createLineBorder(BORDE));
        jScrollPane1.getViewport().setBackground(txtReporte.getBackground());
        jScrollPane1.getVerticalScrollBar().setUnitIncrement(16);

        tarjeta.add(encabezado, BorderLayout.NORTH);
        tarjeta.add(jScrollPane1, BorderLayout.CENTER);
        return tarjeta;
    }

    private JPanel crearPanelAcciones() {
        JPanel acciones = new JPanel(new BorderLayout());
        acciones.setOpaque(false);

        JLabel nota = new JLabel("Los reportes se consultan directamente desde la base de datos del sistema.");
        nota.setForeground(TEXTO_SECUNDARIO);
        nota.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        acciones.add(nota, BorderLayout.WEST);

        prepararBoton(btnGenerar, ACENTO, BLANCO);
        prepararBoton(btnCargar, new Color(229, 236, 242), TEXTO);
        prepararBoton(btnCancelar, BLANCO, TEXTO);

        JPanel grupoBotones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        grupoBotones.setOpaque(false);
        grupoBotones.add(btnCancelar);
        grupoBotones.add(btnCargar);
        grupoBotones.add(btnGenerar);
        acciones.add(grupoBotones, BorderLayout.EAST);
        return acciones;
    }

    private JPanel crearTarjeta() {
        JPanel panel = new JPanel();
        panel.setBackground(BLANCO);
        Border borde = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDE),
                BorderFactory.createEmptyBorder(16, 18, 16, 18));
        panel.setBorder(borde);
        return panel;
    }

    private JPanel grupo(String texto, java.awt.Component componente) {
        return grupo(texto, componente, null);
    }

    private JPanel grupo(String texto, java.awt.Component componente, JLabel etiquetaExistente) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setOpaque(false);
        JLabel etiqueta = etiquetaExistente == null ? new JLabel(texto) : etiquetaExistente;
        etiqueta.setText(texto);
        etiqueta.setForeground(TEXTO_SECUNDARIO);
        etiqueta.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        panel.add(etiqueta, BorderLayout.NORTH);
        panel.add(componente, BorderLayout.CENTER);
        return panel;
    }

    private void prepararCombo(JComboBox<?> combo, int ancho) {
        combo.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        combo.setBackground(BLANCO);
        combo.setForeground(TEXTO);
        combo.setPreferredSize(new Dimension(ancho, 36));
        combo.setBorder(BorderFactory.createLineBorder(BORDE));
    }

    private void prepararSpinner(JSpinner spinner, int ancho) {
        spinner.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        spinner.setPreferredSize(new Dimension(ancho, 36));
        spinner.setBorder(BorderFactory.createLineBorder(BORDE));
        JSpinner.NumberEditor editor = new JSpinner.NumberEditor(spinner, "####");
        editor.getTextField().setFont(new Font("Segoe UI", Font.PLAIN, 13));
        editor.getTextField().setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        spinner.setEditor(editor);
    }

    private void prepararBoton(JButton boton, Color fondo, Color primerPlano) {
        boton.setFont(new Font("Segoe UI", Font.BOLD, 13));
        boton.setBackground(fondo);
        boton.setForeground(primerPlano);
        boton.setFocusPainted(false);
        boton.setOpaque(true);
        boton.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(fondo.equals(BLANCO) ? BORDE : fondo),
                BorderFactory.createEmptyBorder(9, 16, 9, 16)));
        boton.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
    }
}
