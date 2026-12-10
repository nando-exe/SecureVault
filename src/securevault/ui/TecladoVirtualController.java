package securevault.ui;

import java.io.IOException;
import java.net.URL;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.ResourceBundle;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

/**
 * Controlador de TecladoVirtualView.fxml: teclado en pantalla para el PIN / código MFA.
 *
 * <p>Controles de seguridad:</p>
 * <ul>
 *   <li><b>Anti-keylogger:</b> se bloquea el teclado físico; el código solo se
 *       ingresa con clics.</li>
 *   <li><b>Orden aleatorio:</b> los dígitos se reacomodan con SecureRandom al abrir
 *       y después de cada clic, para que la posición del clic no revele el dígito.</li>
 *   <li><b>Sin eco:</b> solo se rellenan círculos, nunca se muestran los dígitos.</li>
 *   <li><b>Read-Once:</b> el código vive en un char[] (nunca en String), se entrega
 *       una sola vez y el búfer interno se sobrescribe con ceros (Arrays.fill).</li>
 * </ul>
 *
 * <p>Uso desde otra pantalla:</p>
 * <pre>
 *   char[] codigo = TecladoVirtualController.solicitar(ventana,
 *           "Verificación MFA", "Ingresa tu código de 6 dígitos");
 *   if (codigo != null) {
 *       try {
 *           // enviar el código al proxy
 *       } finally {
 *           Arrays.fill(codigo, '\0');   // quien lo recibe debe borrarlo
 *       }
 *   }
 * </pre>
 */
public class TecladoVirtualController implements Initializable {

    private static final char[] DIGITOS = {'0', '1', '2', '3', '4', '5', '6', '7', '8', '9'};

    @FXML private VBox raiz;
    @FXML private Label lblTitulo;
    @FXML private Label lblMensaje;
    @FXML private Button btn0, btn1, btn2, btn3, btn4, btn5, btn6, btn7, btn8, btn9;
    @FXML private Circle ind0, ind1, ind2, ind3, ind4, ind5;
    @FXML private Button btnAceptar;

    private final SecureRandom aleatorio = new SecureRandom();
    private Button[] botonesDigito;
    private Circle[] indicadores;
    private char[] bufer;
    private int posicion;
    private char[] resultado;

    public static char[] solicitar(Window propietario, String titulo, String mensaje)
            throws IOException {
        FXMLLoader cargador = new FXMLLoader(
                TecladoVirtualController.class.getResource("TecladoVirtualView.fxml"));
        Parent vista = cargador.load();
        TecladoVirtualController controlador = cargador.getController();
        controlador.lblTitulo.setText(titulo);
        controlador.lblMensaje.setText(mensaje);

        Scene escena = new Scene(vista);
        escena.addEventFilter(KeyEvent.ANY, KeyEvent::consume);

        Stage ventana = new Stage(StageStyle.UTILITY);
        ventana.initModality(Modality.APPLICATION_MODAL);
        if (propietario != null) {
            ventana.initOwner(propietario);
        }
        ventana.setTitle(titulo);
        ventana.setResizable(false);
        ventana.setScene(escena);
        // Si se cierra con la X, se borra lo que se haya tecleado.
        ventana.setOnHidden(e -> controlador.borrarBufer());

        ventana.showAndWait();
        return controlador.entregarCodigo();
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        botonesDigito = new Button[]{btn0, btn1, btn2, btn3, btn4, btn5, btn6, btn7, btn8, btn9};
        indicadores = new Circle[]{ind0, ind1, ind2, ind3, ind4, ind5};
        bufer = new char[indicadores.length];
        posicion = 0;

        // Anti-keylogger también en el nodo raíz (por si la vista se incrusta en otra escena).
        raiz.addEventFilter(KeyEvent.ANY, KeyEvent::consume);

        mezclarDigitos();
        actualizarVista();
    }

    // ---------------- Acciones enlazadas desde el FXML ----------------

    @FXML
    private void pulsarDigito(ActionEvent evento) {
        if (posicion >= bufer.length) {
            return;
        }
        Button boton = (Button) evento.getSource();
        // Se toma el dígito que el botón muestra en este momento (cambia con cada mezcla).
        bufer[posicion] = boton.getText().charAt(0);
        posicion++;
        actualizarVista();
        mezclarDigitos();
    }

    @FXML
    private void borrar(ActionEvent evento) {
        if (posicion > 0) {
            posicion--;
            bufer[posicion] = '\0';
            actualizarVista();
        }
    }

    @FXML
    private void limpiar(ActionEvent evento) {
        borrarBufer();
        actualizarVista();
        mezclarDigitos();
    }

    @FXML
    private void aceptar(ActionEvent evento) {
        if (posicion != bufer.length) {
            return;
        }
        resultado = Arrays.copyOf(bufer, bufer.length);
        borrarBufer();
        cerrar();
    }

    @FXML
    private void cancelar(ActionEvent evento) {
        borrarBufer();
        resultado = null;
        cerrar();
    }

    private void mezclarDigitos() {
        char[] orden = Arrays.copyOf(DIGITOS, DIGITOS.length);
        for (int i = orden.length - 1; i > 0; i--) {
            int j = aleatorio.nextInt(i + 1);
            char tmp = orden[i];
            orden[i] = orden[j];
            orden[j] = tmp;
        }
        for (int i = 0; i < botonesDigito.length; i++) {
            botonesDigito[i].setText(String.valueOf(orden[i]));
        }
    }

    private void actualizarVista() {
        for (int i = 0; i < indicadores.length; i++) {
            indicadores[i].getStyleClass().remove("indicador-lleno");
            if (i < posicion) {
                indicadores[i].getStyleClass().add("indicador-lleno");
            }
        }
        btnAceptar.setDisable(posicion != bufer.length);
    }

    private void borrarBufer() {
        Arrays.fill(bufer, '\0');
        posicion = 0;
    }

    private char[] entregarCodigo() {
        char[] entrega = resultado;
        resultado = null;
        return entrega;
    }

    private void cerrar() {
        ((Stage) raiz.getScene().getWindow()).close();
    }
}
