package com.example.proyecto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Toast;

import java.io.IOException;

public class PreparacionFragment extends Fragment {
    private ActivityResultLauncher<Intent> cameraLauncher;
    private ActivityResultLauncher<String> galleryLauncher;
    private ImageView vistaPreviaImagen;
    private Bitmap imagenParaPuzzle;


    public static PreparacionFragment newInstance(String param1, String param2) {
        PreparacionFragment fragment = new PreparacionFragment();
        Bundle args = new Bundle();
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
        }
        imagenParaPuzzle = BitmapFactory.decodeResource(getResources(), R.drawable.foto_predeterminada);
        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    // 2. ¿La foto se tomó con éxito?
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {

                        // 3. Extraer la imagen de los datos devueltos
                        Bundle extras = result.getData().getExtras();
                        imagenParaPuzzle = (Bitmap) extras.get("data");

                        // 4. Mostrarla en la interfaz
                        vistaPreviaImagen.setImageBitmap(imagenParaPuzzle);
                    }
                }
        );
        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        // Convertir la URI recibida a un Bitmap
                        Bitmap bitmapDesdeGaleria = convertirUriABitmap(uri);
                        if (bitmapDesdeGaleria != null) {
                            imagenParaPuzzle = bitmapDesdeGaleria;
                            vistaPreviaImagen.setImageBitmap(imagenParaPuzzle);
                        }
                    }
                }
        );
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_preparacion, container, false);

    }

    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        // ... (código anterior de la cámara y galería) ...

        Spinner sp_dificultad = view.findViewById(R.id.spDificultad);
        Button bt_comenzar = view.findViewById(R.id.btJugar);

        bt_comenzar.setOnClickListener(v -> {
            if (imagenParaPuzzle == null) {
                Toast.makeText(requireContext(), "Por favor selecciona una imagen", Toast.LENGTH_SHORT).show();
                return;
            }

            // 1. Obtener la dimensión del Spinner
            // La posición 0 es 2x2, la 1 es 3x3, etc. Por lo tanto: dimensión = posición + 2
            int dimension = sp_dificultad.getSelectedItemPosition() + 2;

            // 2. Procesar la imagen
            Bitmap imagenCuadrada = recortarCentroCuadrado(imagenParaPuzzle);
            Bitmap[] piezasDelJuego = dividirImagen(imagenCuadrada, dimension);

            // 3. Preparar los datos para el GameFragment
            // ¡Atención al siguiente paso de arquitectura!
            iniciarJuego(piezasDelJuego, dimension);
        });
    }
    private void mostrarDialogoOpciones() {
        // 1. Definir las opciones que verá el usuario
        CharSequence[] opciones = {"Tomar Foto", "Elegir de Galería", "Cancelar"};

        // 2. Construir el AlertDialog
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Selecciona una opción");

        // 3. Configurar qué pasa al hacer clic en cada opción
        builder.setItems(opciones, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int item) {
                if (opciones[item].equals("Tomar Foto")) {
                    abrirCamara(); // Llama a tu método que usa cameraLauncher
                } else if (opciones[item].equals("Elegir de Galería")) {
                    abrirGaleria(); // Llama a tu método que usa galleryLauncher
                } else if (opciones[item].equals("Cancelar")) {
                    dialog.dismiss(); // Cierra el cuadro de diálogo
                }
            }
        });

        // 4. Mostrar el diálogo en pantalla
        builder.show();
    }

    private void abrirCamara() {
        Intent intentCamara = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        cameraLauncher.launch(intentCamara);
    }

    private void abrirGaleria() {
        galleryLauncher.launch("image/*");
    }

    private Bitmap convertirUriABitmap(Uri uri) {
        try {
            // Android 9 (API 28) o superior usa ImageDecoder
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.Source source = ImageDecoder.createSource(requireActivity().getContentResolver(), uri);
                return ImageDecoder.decodeBitmap(source);
            } else {
                // Versiones anteriores usan MediaStore
                return MediaStore.Images.Media.getBitmap(requireActivity().getContentResolver(), uri);
            }
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    private Bitmap recortarCentroCuadrado(Bitmap bitmapOriginal) {
        int ancho = bitmapOriginal.getWidth();
        int alto = bitmapOriginal.getHeight();

        // El tamaño del cuadrado será el lado más corto de la imagen original
        int tamanoCuadrado = Math.min(ancho, alto);

        // Calculamos desde dónde empezar a cortar para que quede centrado
        int x = (ancho - tamanoCuadrado) / 2;
        int y = (alto - tamanoCuadrado) / 2;

        // Retornamos la nueva imagen recortada
        return Bitmap.createBitmap(bitmapOriginal, x, y, tamanoCuadrado, tamanoCuadrado);
    }

    private Bitmap[] dividirImagen(Bitmap imagenCuadrada, int dimension) {
        // La dimensión será 2, 3, 4 o 5
        int totalPiezas = dimension * dimension;
        Bitmap[] piezas = new Bitmap[totalPiezas];

        int anchoPieza = imagenCuadrada.getWidth() / dimension;
        int altoPieza = imagenCuadrada.getHeight() / dimension;

        int indice = 0;
        for (int y = 0; y < dimension; y++) {
            for (int x = 0; x < dimension; x++) {
                // La última pieza (esquina inferior derecha) es el hueco vacío
                if (y == dimension - 1 && x == dimension - 1) {
                    piezas[indice] = null; // Representa el espacio vacío
                } else {
                    // Cortamos el trozo correspondiente
                    piezas[indice] = Bitmap.createBitmap(
                            imagenCuadrada,
                            x * anchoPieza,
                            y * altoPieza,
                            anchoPieza,
                            altoPieza
                    );
                }
                indice++;
            }
        }
        return piezas;
    }
}