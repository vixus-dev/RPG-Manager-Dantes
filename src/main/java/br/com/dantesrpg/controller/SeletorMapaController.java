package br.com.dantesrpg.controller;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.control.ListView;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import br.com.dantesrpg.controller.service.MapaCombateCoordinator;
import br.com.dantesrpg.model.map.generation.MapGenerator;
import br.com.dantesrpg.model.map.generation.PaletaBioma;
import br.com.dantesrpg.model.map.generation.salas.Encontros;
import br.com.dantesrpg.model.map.generation.salas.MapaSalas;
import br.com.dantesrpg.model.resources.CatalogoBestiario;
import br.com.dantesrpg.model.resources.FileLoader;

public class SeletorMapaController {

    @FXML
    private ListView<String> listaMapas;
    @FXML
    private ComboBox<String> comboBioma;
    @FXML
    private ComboBox<String> comboTamanho;
    @FXML
    private ComboBox<String> comboDensidade;

    @FXML private Button btnCarregarArquivo;
    @FXML private ComboBox<String> comboModo;
    @FXML private HBox linhaDensidade;
    @FXML private VBox opcoesSalas;
    @FXML private ComboBox<Integer> comboQuantidade;
    @FXML private TextField campoSemente;
    @FXML private ComboBox<String> comboEncontro;
    @FXML private VBox opcoesSorteio;
    @FXML private ComboBox<String> comboAndar;
    @FXML private ComboBox<Integer> comboGrau;
    @FXML private TextField campoTags;

    private MapaCombateCoordinator mapaCoordinator;
    private File pastaMapas;

    public void initData(MapaCombateCoordinator mapaCoordinator) {
        this.mapaCoordinator = mapaCoordinator;
        
        File opt1 = new File(System.getProperty("user.dir") + File.separator + "src" + File.separator + "main"
                + File.separator + "resources" + File.separator + "mapas");
        
        if (opt1.exists() && opt1.isDirectory()) {
            pastaMapas = opt1;
        } else {
            pastaMapas = new File(System.getProperty("user.dir") + File.separator + "src" + File.separator + "mapas");
        }
        
        carregarListaArquivos();
        
        btnCarregarArquivo.disableProperty().bind(listaMapas.getSelectionModel().selectedItemProperty().isNull());
        comboBioma.getItems().setAll(PaletaBioma.nomes());
        comboBioma.getSelectionModel().selectFirst();
        
        comboTamanho.setItems(FXCollections.observableArrayList("15x15 (Pequeno)", "25x25 (Médio)", "40x40 (Grande)", "60x60 (Gigante)"));
        comboTamanho.getSelectionModel().select(1);
        
        comboDensidade.setItems(FXCollections.observableArrayList("Baixa", "Média", "Alta"));
        comboDensidade.getSelectionModel().select(1);

        comboModo.getItems().setAll("Clássico", "Salas expansíveis");
        comboModo.getSelectionModel().selectFirst();
        var salas = comboModo.getSelectionModel().selectedIndexProperty().isEqualTo(1);
        opcoesSalas.visibleProperty().bind(salas);
        opcoesSalas.managedProperty().bind(salas);
        linhaDensidade.visibleProperty().bind(salas.not());
        linhaDensidade.managedProperty().bind(linhaDensidade.visibleProperty());

        comboQuantidade.getItems().setAll(1, 2, 3, 4, 5, 6, 8, 10, 12);
        comboQuantidade.setValue(3);
        novaSemente();
        comboEncontro.getItems().setAll("Salas vazias", "Sortear por andar");
        comboEncontro.getSelectionModel().selectFirst();
        comboGrau.getItems().setAll(1, 2, 3, 4, 5);
        comboGrau.setValue(5);
        var sorteio = comboEncontro.getSelectionModel().selectedIndexProperty().isEqualTo(1);
        opcoesSorteio.visibleProperty().bind(sorteio);
        opcoesSorteio.managedProperty().bind(sorteio);
        sorteio.addListener((obs, antigo, ativo) -> {
            if (ativo && comboAndar.getItems().isEmpty()) carregarAndares();
        });
    }

    @FXML
    private void novaSemente() {
        campoSemente.setText(Integer.toString(ThreadLocalRandom.current().nextInt(Integer.MAX_VALUE)));
    }

    private void carregarAndares() {
        try {
            var andares = CatalogoBestiario.carregar().values().stream()
                    .flatMap(dados -> CatalogoBestiario.andares(dados).stream())
                    .distinct().sorted().toList();
            if (andares.isEmpty()) throw new IllegalStateException("Bestiário sem andares disponíveis.");
            comboAndar.getItems().setAll(andares);
            comboAndar.setValue(andares.contains(comboBioma.getValue()) ? comboBioma.getValue() : andares.getFirst());
        } catch (IllegalStateException | IllegalArgumentException e) {
            comboEncontro.getSelectionModel().selectFirst();
            informarErro(e.getMessage());
        }
    }

    private void informarErro(String mensagem) {
        Alert alerta = new Alert(Alert.AlertType.ERROR, mensagem);
        alerta.initOwner(listaMapas.getScene().getWindow());
        alerta.setHeaderText("Confira a configuração da arena");
        alerta.showAndWait();
    }

    private void carregarListaArquivos() {
        List<String> names = FileLoader.listarArquivosDeDiretorio("/mapas/", ".png", true);
        List<String> jpgs = FileLoader.listarArquivosDeDiretorio("/mapas/", ".jpg", true);
        names.addAll(jpgs);
        
        // Remove duplicatas e ordena
        List<String> ordenados = new ArrayList<>(new java.util.HashSet<>(names));
        java.util.Collections.sort(ordenados, String.CASE_INSENSITIVE_ORDER);
        
        listaMapas.setItems(FXCollections.observableArrayList(ordenados));
    }

    @FXML
    private void onCarregarArquivoClick() {
        String selecionado = listaMapas.getSelectionModel().getSelectedItem();
        if (selecionado == null) {
            return;
        }
        
        // Carrega usando o caminho de recurso relativo consolidado
        mapaCoordinator.carregarNovaArenaLogic("/mapas/" + selecionado);
        fecharJanela();
    }

    @FXML
    private void onProcurarWindowsClick() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Abrir Imagem de Mapa");
        fileChooser.getExtensionFilters().addAll(new FileChooser.ExtensionFilter("Imagens de Mapa", "*.png", "*.jpg"));
        if (pastaMapas.exists()) fileChooser.setInitialDirectory(pastaMapas);
        
        File selectedFile = fileChooser.showOpenDialog(listaMapas.getScene().getWindow());
        if (selectedFile != null) {
            mapaCoordinator.carregarNovaArenaLogic(selectedFile);
            fecharJanela();
        }
    }

    @FXML
    private void onGerarMapaClick() {
        int indexTamanho = comboTamanho.getSelectionModel().getSelectedIndex();
        int size = indexTamanho == 0 ? 15 : (indexTamanho == 1 ? 25 : (indexTamanho == 2 ? 40 : 60));
        
        String bioma = comboBioma.getValue();
        try {
            if (opcoesSalas.isVisible()) {
                long semente = Long.parseLong(campoSemente.getText().trim());
                boolean sortear = opcoesSorteio.isVisible();
                String andar = sortear ? comboAndar.getValue() : bioma;
                var mapa = MapaSalas.gerar(size, size, semente, bioma, andar, comboQuantidade.getValue());
                var encontros = Encontros.vazios();
                if (sortear) {
                    var tags = Stream.of(campoTags.getText().split(",")).map(String::trim)
                            .filter(tag -> !tag.isBlank()).map(tag -> tag.toUpperCase(Locale.ROOT)).distinct().toList();
                    encontros = Encontros.aleatorios(comboGrau.getValue(), tags, false, 100);
                    encontros.esvaziar(1);
                }
                mapaCoordinator.carregarArenaSalas(mapa, encontros);
            } else {
                mapaCoordinator.carregarArenaProcedural(
                        MapGenerator.gerarMapaProcedural(size, size, bioma, comboDensidade.getValue()));
            }
            fecharJanela();
        } catch (NumberFormatException e) {
            informarErro("Use um número inteiro de até 64 bits como semente.");
            campoSemente.requestFocus();
        } catch (IllegalArgumentException | IllegalStateException e) {
            informarErro(e.getMessage());
        }
    }

    private void fecharJanela() {
        Stage stage = (Stage) listaMapas.getScene().getWindow();
        stage.close();
    }
}
