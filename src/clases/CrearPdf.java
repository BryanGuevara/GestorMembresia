package clases;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;
import java.awt.Desktop;
import java.io.File;
import java.io.FileOutputStream;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import javax.swing.JOptionPane;

public class CrearPdf {

    String nombre = "";
    String conocido = "";
    String iglesia = "";
    String dui = "";
    String fecha = "";
    String genero = "";
    String estado = "";
    String[][] cargos;
    String[] sociedades;
    public String filePath = "";

    Font fontTitulo = new Font(Font.FontFamily.HELVETICA, 20, Font.BOLD, new BaseColor(50, 50, 50));
    Font fontSubtitulo = new Font(Font.FontFamily.HELVETICA, 14, Font.BOLD, new BaseColor(70, 70, 70));
    Font fontTablaHeader = new Font(Font.FontFamily.HELVETICA, 11, Font.BOLD, BaseColor.WHITE);
    Font fontTablaNormal = new Font(Font.FontFamily.HELVETICA, 10, Font.NORMAL, BaseColor.DARK_GRAY);
    Font fontEtiqueta = new Font(Font.FontFamily.HELVETICA, 10, Font.BOLD, BaseColor.DARK_GRAY);
    Font fontValor = new Font(Font.FontFamily.HELVETICA, 10, Font.NORMAL, BaseColor.BLACK);
    Font fontSmallInfo = new Font(Font.FontFamily.HELVETICA, 8, Font.ITALIC, BaseColor.GRAY);

    public void ObtenerDatos(String guid, String FilePath) {
        try {
            Connection cn = DBConexion.conexion();
            PreparedStatement pst = cn.prepareStatement("SELECT * FROM miembros WHERE GUID = ?");
            pst.setString(1, guid);
            ResultSet rs = pst.executeQuery();

            if (rs.next()) {
                dui = valorSeguro(rs.getString("DUI"));
                nombre = valorSeguro(rs.getString("NombreCompleto"));
                conocido = rs.getString("ConocidoPor");
                genero = valorSeguro(rs.getString("Genero"));
                fecha = valorSeguroFecha(rs.getDate("FechaNacimiento"));
                estado = valorSeguro(rs.getString("Estado"));
                filePath = FilePath;

                iglesia = estado.equalsIgnoreCase("Ex Miembro")
                        ? limpiarNombre(rs.getString("ConocidoIglesia"))
                        : rs.getString("ConocidoIglesia");

                List<String[]> listaCargos = new ArrayList<>();
                Set<String> listaSociedades = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

                if (!estado.equalsIgnoreCase("Fallecido") && !estado.equalsIgnoreCase("Ex Miembro")) {
                    PreparedStatement cargoPst = cn.prepareStatement("SELECT * FROM miembro_cargos WHERE GUIDMiembro = ?");
                    cargoPst.setString(1, guid);
                    ResultSet rsCargo = cargoPst.executeQuery();

                    while (rsCargo.next()) {
                        String cargo = rsCargo.getString("Cargo");
                        String sociedad = rsCargo.getString("Sociedad");

                        if (!cargo.equalsIgnoreCase("Miembro")) {
                            boolean yaExiste = listaCargos.stream().anyMatch(f
                                    -> f[0].equalsIgnoreCase(cargo) && f[1].equalsIgnoreCase(sociedad)
                            );
                            if (!yaExiste) {
                                listaCargos.add(new String[]{cargo, sociedad});
                            }
                        }

                        if (!sociedad.equalsIgnoreCase("General")) {
                            String limpia = limpiarParentesis(sociedad);
                            if (!limpia.isBlank()) {
                                listaSociedades.add(limpia);
                            }
                        }
                    }

                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");
                    LocalDate fechaNacimiento = LocalDate.parse(fecha, formatter);
                    LocalDate fechaHoy = LocalDate.now();

                    int edad = Period.between(fechaNacimiento, fechaHoy).getYears();

                    if (edad > 0) {
                        if (edad < 15) {
                            listaSociedades.add("Heraldos Portadores de Esperanza");
                        }
                        if (edad < 36) {
                            listaSociedades.add("Jóvenes Embajadores de Cristo");
                        }
                    }

                    String sociedadGenero = genero.equalsIgnoreCase("Masculino")
                            ? "Héroes de la Fe"
                            : "Señoras y Señoritas Colaboradoras de Cristo";

                    listaSociedades.add(sociedadGenero);

                }

                listaCargos.sort(Comparator.comparing((String[] f) -> f[1].toLowerCase()));

                cargos = listaCargos.toArray(new String[0][0]);
                sociedades = listaSociedades.toArray(new String[0]);
            }

        } catch (Exception e) {
            System.err.println("Error al obtener datos: " + e.getMessage());
        }
    }

    private String limpiarParentesis(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.replaceAll("\\s*\\(.*?\\)", "").trim();
    }

    public void generarPDF() {
        Document document = new Document();
        try {
            PdfWriter.getInstance(document, new FileOutputStream(filePath));
            document.open();

            Paragraph title = new Paragraph("Datos de " + iglesia, fontTitulo);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(15f);
            document.add(title);

            document.add(new Chunk(new com.itextpdf.text.pdf.draw.LineSeparator(1f, 100f, BaseColor.LIGHT_GRAY, Element.ALIGN_CENTER, -1)));
            document.add(new Paragraph("\n"));

            PdfPTable infoTable = new PdfPTable(4);
            infoTable.setWidthPercentage(100);
            infoTable.setSpacingBefore(10f);
            infoTable.setSpacingAfter(20f);
            float[] columnWidths = {0.25f, 0.25f, 0.25f, 0.25f};
            infoTable.setWidths(columnWidths);

            addInfoCellNoBorder(infoTable, "Nombre completo:", nombre, fontEtiqueta, fontValor, 3);

            String conocidoPorDisplay = (iglesia != null ? iglesia : "")
                    + ((iglesia != null && conocido != null && !conocido.isBlank()) ? " / " : "")
                    + (conocido != null ? conocido : "");
            addInfoCellNoBorder(infoTable, "Conocido por:", conocidoPorDisplay, fontEtiqueta, fontValor, 3);

            addInfoCellNoBorder(infoTable, "DUI:", dui, fontEtiqueta, fontValor, 1);
            addInfoCellNoBorder(infoTable, "Fecha de Nacimiento:", fecha, fontEtiqueta, fontValor, 1);
            addInfoCellNoBorder(infoTable, "Género:", genero, fontEtiqueta, fontValor, 1);
            addInfoCellNoBorder(infoTable, "Estado:", estado, fontEtiqueta, fontValor, 1);

            document.add(infoTable);

            document.add(new Chunk(new com.itextpdf.text.pdf.draw.LineSeparator(1f, 100f, BaseColor.LIGHT_GRAY, Element.ALIGN_CENTER, -1)));
            document.add(new Paragraph("\n"));

            if (!estado.equalsIgnoreCase("Fallecido") && !estado.equalsIgnoreCase("Ex Miembro")
                    && !estado.equalsIgnoreCase("Disciplina")) {
                Paragraph pCargos = new Paragraph("Cargos\n\n", fontSubtitulo);
                pCargos.setSpacingBefore(10f);
                pCargos.setAlignment(Element.ALIGN_CENTER);

                if (cargos != null && cargos.length > 0) {
                    Map<String, List<String>> cargosPorSociedad = new LinkedHashMap<>();
                    for (String[] fila : cargos) {
                        String cargo = fila[0];
                        String sociedad = fila[1];
                        cargosPorSociedad.computeIfAbsent(sociedad, k -> new ArrayList<>()).add(cargo);
                    }

                    PdfPTable cargosTable = new PdfPTable(2);
                    cargosTable.setWidthPercentage(80);
                    cargosTable.setHorizontalAlignment(Element.ALIGN_CENTER);
                    cargosTable.setSpacingAfter(20f);
                    cargosTable.setWidths(new float[]{0.5f, 0.5f});

                    PdfPCell ch1 = new PdfPCell(new Phrase("Sociedad", fontTablaHeader));
                    ch1.setHorizontalAlignment(Element.ALIGN_CENTER);
                    ch1.setBackgroundColor(new BaseColor(60, 60, 60));
                    ch1.setPadding(7);
                    cargosTable.addCell(ch1);

                    PdfPCell ch2 = new PdfPCell(new Phrase("Cargos", fontTablaHeader));
                    ch2.setHorizontalAlignment(Element.ALIGN_CENTER);
                    ch2.setBackgroundColor(new BaseColor(60, 60, 60));
                    ch2.setPadding(7);
                    cargosTable.addCell(ch2);

                    for (Map.Entry<String, List<String>> entry : cargosPorSociedad.entrySet()) {
                        PdfPCell sociedadCell = new PdfPCell(new Phrase(entry.getKey(), fontTablaNormal));
                        sociedadCell.setHorizontalAlignment(Element.ALIGN_CENTER);
                        cargosTable.addCell(sociedadCell);

                        String cargosConcatenados = String.join(" / ", entry.getValue());
                        PdfPCell cargosCell = new PdfPCell(new Phrase(cargosConcatenados, fontTablaNormal));
                        cargosCell.setHorizontalAlignment(Element.ALIGN_CENTER);
                        cargosTable.addCell(cargosCell);
                    }
                    if (!cargosPorSociedad.isEmpty()) {
                        document.add(pCargos);
                        document.add(cargosTable);
                    }
                }

                Paragraph pSociedades = new Paragraph("Sociedades\n\n", fontSubtitulo);
                pSociedades.setSpacingBefore(15f);
                pSociedades.setAlignment(Element.ALIGN_CENTER);
                document.add(pSociedades);

                if (sociedades != null && sociedades.length > 0) {
                    PdfPTable sociedadesTable = new PdfPTable(1);
                    sociedadesTable.setWidthPercentage(80);
                    sociedadesTable.setHorizontalAlignment(Element.ALIGN_CENTER);
                    sociedadesTable.setSpacingAfter(20f);

                    PdfPCell header = new PdfPCell(new Phrase("Sociedades", fontTablaHeader));
                    header.setHorizontalAlignment(Element.ALIGN_CENTER);
                    header.setBackgroundColor(new BaseColor(60, 60, 60));
                    header.setPadding(7);
                    sociedadesTable.addCell(header);

                    for (String sociedad : sociedades) {
                        PdfPCell cell = new PdfPCell(new Phrase(sociedad, fontTablaNormal));
                        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                        sociedadesTable.addCell(cell);
                    }

                    document.add(sociedadesTable);
                } else {
                    document.add(new Paragraph("No pertenece a sociedades activas.", fontSmallInfo));
                }
            } else {

                String mensaje = "";
                if (estado.equalsIgnoreCase("Fallecido")) {
                    mensaje = "Este miembro ha partido a la presencia del Señor, por lo que ya no presenta cargos ni sociedades activas.";
                } else if (estado.equalsIgnoreCase("Disciplina")) {
                    mensaje = "Este miembro se encuentra en Disciplina, no puede tener cargos.";
                } else if (estado.equalsIgnoreCase("Ex Miembro")) {
                    mensaje = "Este miembro ya no pertenece a la membresía de esta iglesia.";
                }

                document.add(new Paragraph(mensaje, fontSmallInfo));
            }

            document.close();

        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    public void generarPDFIndividual(String guid, String FilePath) {
        ObtenerDatos(guid, FilePath);
        generarPDF();
        JOptionPane.showMessageDialog(null, "PDF generado exitosamente:\n" + filePath, "PDF Generado", JOptionPane.INFORMATION_MESSAGE);
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(new File(filePath));
            }
        } catch (Exception e) {
            System.err.println("No se pudo abrir el archivo: " + e.getMessage());
        }
    }

    public void generarTodosLosPDF() {
        try {
            String userHome = System.getProperty("user.home");
            File carpetaMiembros = new File(userHome + File.separator + "Desktop" + File.separator + "Miembros");

            if (!carpetaMiembros.exists()) {
                if (!carpetaMiembros.mkdir()) {
                    JOptionPane.showMessageDialog(null, "No se pudo crear la carpeta 'Miembros'.", "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }
            }

            Connection cn = DBConexion.conexion();
            PreparedStatement pst = cn.prepareStatement("SELECT GUID, ConocidoIglesia FROM miembros");
            ResultSet rs = pst.executeQuery();

            int total = 0;
            while (rs.next()) {
                String guid = rs.getString("GUID");
                String nombreArchivo = limpiarNombreArchivo(rs.getString("ConocidoIglesia"));
                if (nombreArchivo.isBlank()) {
                    nombreArchivo = "Miembro_" + guid;
                }
                String rutaPDF = carpetaMiembros.getAbsolutePath() + File.separator + nombreArchivo + ".pdf";
                ObtenerDatos(guid, rutaPDF);
                generarPDF();
                total++;
            }

            JOptionPane.showMessageDialog(null, "Se generaron " + total + " archivos PDF en:\n" + carpetaMiembros.getAbsolutePath(), "Proceso completado", JOptionPane.INFORMATION_MESSAGE);

        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Error al generar los PDFs:\n" + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void generarPDFListadoCargos(String filePath) {
        Document document = new Document(PageSize.A4, 36, 36, 54, 54);
        try {
            PdfWriter writer = PdfWriter.getInstance(document, new FileOutputStream(filePath));
            document.open();

            Paragraph titulo = new Paragraph("Listado de Cargos", fontTitulo);
            titulo.setAlignment(Element.ALIGN_CENTER);
            titulo.setSpacingAfter(20f);
            document.add(titulo);

            Map<String, List<String[]>> cargosPorSociedad = new HashMap<>();
            Connection cn = DBConexion.conexion();
            PreparedStatement pst = cn.prepareStatement(
                    "SELECT m.NombreCompleto, mc.Cargo, mc.Sociedad "
                    + "FROM miembro_cargos mc "
                    + "JOIN miembros m ON mc.GUIDMiembro = m.GUID "
                    + "WHERE m.Estado NOT IN ('Fallecido', 'Ex Miembro') "
                    + "AND mc.Cargo <> 'Miembro' "
                    + "ORDER BY m.NombreCompleto"
            );
            ResultSet rs = pst.executeQuery();
            while (rs.next()) {
                String nombreMiembro = valorSeguro(rs.getString("NombreCompleto"));
                String cargo = valorSeguro(rs.getString("Cargo"));
                String sociedad = rs.getString("Sociedad");
                cargosPorSociedad.computeIfAbsent(sociedad, k -> new ArrayList<>())
                        .add(new String[]{nombreMiembro, cargo});
            }
            rs.close();
            pst.close();
            cn.close();

            List<String> ordenPrioridadSociedades = Arrays.asList(
                    "Familia Pastoral",
                    "Comité de Servidores",
                    "Jóvenes Embajadores de Cristo",
                    "Señoras y Señoritas Colaboradoras de Cristo",
                    "Héroes de la Fe",
                    "Heraldos Portadores de Esperanza"
            );

            List<String> prioritarias = ordenPrioridadSociedades.stream()
                    .filter(cargosPorSociedad::containsKey)
                    .collect(Collectors.toList());

            List<String> resto = cargosPorSociedad.keySet().stream()
                    .filter(soc -> !ordenPrioridadSociedades.contains(soc))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .collect(Collectors.toList());

            List<String> sociedadesOrdenadas = new ArrayList<>();
            sociedadesOrdenadas.addAll(prioritarias);
            sociedadesOrdenadas.addAll(resto);

            List<String> ordenPrioridadCargos = Arrays.asList(
                    "Pastor", "Pastora",
                    "Presidente", "Presidenta",
                    "Vice-Presidente", "Vice-Presidenta",
                    "Secretario", "Secretaria",
                    "Pro-Secretario", "Pro-Secretaria",
                    "Tesorero", "Tesorera"
            );

            for (String sociedad : sociedadesOrdenadas) {
                Paragraph pSociedad = new Paragraph(sociedad, fontSubtitulo);
                pSociedad.setAlignment(Element.ALIGN_CENTER);
                pSociedad.setSpacingBefore(15f);
                pSociedad.setSpacingAfter(10f);

                PdfPTable tabla = new PdfPTable(2);
                tabla.setWidths(new float[]{0.6f, 0.4f});
                tabla.setWidthPercentage(90);
                tabla.setKeepTogether(true);

                PdfPCell cell1 = new PdfPCell(new Phrase("Miembro", fontTablaHeader));
                cell1.setHorizontalAlignment(Element.ALIGN_CENTER);
                cell1.setBackgroundColor(new BaseColor(60, 60, 60));
                cell1.setPadding(7);
                tabla.addCell(cell1);

                PdfPCell cell2 = new PdfPCell(new Phrase("Cargo", fontTablaHeader));
                cell2.setHorizontalAlignment(Element.ALIGN_CENTER);
                cell2.setBackgroundColor(new BaseColor(60, 60, 60));
                cell2.setPadding(7);
                tabla.addCell(cell2);

                List<String[]> filas = cargosPorSociedad.get(sociedad);

                Map<String, List<String>> cargosPorMiembro = new LinkedHashMap<>();
                for (String[] fila : filas) {
                    String nombre = fila[0];
                    String cargo = fila[1];
                    cargosPorMiembro.computeIfAbsent(nombre, k -> new ArrayList<>()).add(cargo);
                }

                List<String[]> filasAgrupadas = new ArrayList<>();
                for (Map.Entry<String, List<String>> entry : cargosPorMiembro.entrySet()) {
                    String nombre = entry.getKey();
                    String cargosConcatenados = String.join(" / ", entry.getValue());
                    filasAgrupadas.add(new String[]{nombre, cargosConcatenados});
                }

                List<String[]> prioritarios = new ArrayList<>();
                List<String[]> otros = new ArrayList<>();

                for (String[] fila : filasAgrupadas) {
                    boolean esPrioritario = false;
                    String[] cargos = fila[1].split(" / ");
                    for (String c : cargos) {
                        if (ordenPrioridadCargos.stream().anyMatch(pref -> c.equalsIgnoreCase(pref))) {
                            esPrioritario = true;
                            break;
                        }
                    }
                    if (esPrioritario) {
                        prioritarios.add(fila);
                    } else {
                        otros.add(fila);
                    }
                }

                prioritarios.sort(Comparator.comparingInt(f -> {
                    String[] cargos = f[1].split("/");
                    for (String c : cargos) {
                        for (int i = 0; i < ordenPrioridadCargos.size(); i++) {
                            if (c.equalsIgnoreCase(ordenPrioridadCargos.get(i))) {
                                return i;
                            }
                        }
                    }
                    return ordenPrioridadCargos.size();
                }));

                otros.sort(Comparator.comparing(f -> f[0].toLowerCase()));

                List<String[]> finalOrden = new ArrayList<>();
                finalOrden.addAll(prioritarios);
                finalOrden.addAll(otros);

                for (String[] fila : finalOrden) {
                    PdfPCell celdaNombre = new PdfPCell(new Phrase(fila[0], fontTablaNormal));
                    PdfPCell celdaCargo = new PdfPCell(new Phrase(fila[1], fontTablaNormal));
                    celdaNombre.setHorizontalAlignment(Element.ALIGN_CENTER);
                    celdaCargo.setHorizontalAlignment(Element.ALIGN_CENTER);
                    tabla.addCell(celdaNombre);
                    tabla.addCell(celdaCargo);
                }

                PdfContentByte cb = writer.getDirectContent();
                float yCursor = writer.getVerticalPosition(true);
                ColumnText ctMedida = new ColumnText(cb);
                ctMedida.setSimpleColumn(
                        document.left(),
                        document.bottomMargin(),
                        document.right(),
                        yCursor
                );
                ctMedida.addElement(pSociedad);
                ctMedida.addElement(tabla);
                int status = ctMedida.go(true);

                if ((status & ColumnText.NO_MORE_TEXT) == 0) {
                    document.newPage();
                }

                document.add(pSociedad);
                document.add(tabla);
            }

            document.close();
            JOptionPane.showMessageDialog(null, "PDF completo generado en:\n" + filePath);
        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(null, "Error al generar PDF:\n" + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void generarPDFListadoMiembros(String filePath) {
        Document document = new Document();
        try {
            PdfWriter writer = PdfWriter.getInstance(document, new FileOutputStream(filePath));
            document.open();

            Paragraph title = new Paragraph("Listado de Miembros", fontTitulo);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(15f);
            document.add(title);
            document.add(new Chunk(new com.itextpdf.text.pdf.draw.LineSeparator(1f, 100f, BaseColor.LIGHT_GRAY, Element.ALIGN_CENTER, -1)));

            float[] columnWidths = {0.15f, 0.4f, 0.2f, 0.25f};
            float tableWidthPercentage = 100f;

            Connection cn = DBConexion.conexion();
            LocalDate eighteenYearsAgo = LocalDate.now().minusYears(18);
            String eighteenYearsAgoStr = eighteenYearsAgo.format(DateTimeFormatter.ISO_LOCAL_DATE);

            String sql = "SELECT DUI, NombreCompleto, ConocidoPor, FechaNacimiento, Estado FROM miembros WHERE Estado = 'Activo' AND FechaNacimiento <= ?"
                    + " ORDER BY NombreCompleto ASC";

            PreparedStatement pst = cn.prepareStatement(sql);
            int index = 1;
            pst.setString(index++, eighteenYearsAgoStr);
            ResultSet rs = pst.executeQuery();

            DateTimeFormatter inputFormatter = DateTimeFormatter.ISO_LOCAL_DATE;
            DateTimeFormatter outputFormatter = DateTimeFormatter.ofPattern("dd 'de' MMMM 'del' yyyy", new Locale("es", "ES"));

            boolean hasData = false;
            PdfContentByte cb = writer.getDirectContent();

            PdfPTable table = createMemberTableHeader(columnWidths);

            float yPos = document.top();

            while (rs.next()) {
                hasData = true;

                String dui = valorSeguro(rs.getString("DUI"));
                String nombreCompleto = valorSeguro(rs.getString("NombreCompleto"));
                String conocidoPor = rs.getString("ConocidoPor");
                String fechaNacimientoStr = rs.getString("FechaNacimiento");

                String fechaFormateada = "N/A";
                if (fechaNacimientoStr != null && !fechaNacimientoStr.isEmpty()) {
                    try {
                        LocalDate fechaNacimiento = LocalDate.parse(fechaNacimientoStr, inputFormatter);
                        fechaFormateada = fechaNacimiento.format(outputFormatter);
                    } catch (Exception e) {
                        System.err.println("Fecha inválida para DUI: " + dui);
                    }
                }

                PdfPTable simulatedTable = createMemberTableHeader(columnWidths);
                addTableRow(simulatedTable, dui, nombreCompleto, conocidoPor, fechaFormateada);

                ColumnText ct = new ColumnText(cb);
                ct.setSimpleColumn(document.left(), document.bottom(), document.right(), yPos);
                ct.addElement(simulatedTable);
                int status = ct.go(true);

                if ((status & ColumnText.NO_MORE_TEXT) == 0) {
                    document.add(table);
                    document.newPage();
                    table = createMemberTableHeader(columnWidths);
                }

                addTableRow(table, dui, nombreCompleto, conocidoPor, fechaFormateada);
            }

            rs.close();
            pst.close();
            cn.close();

            if (hasData) {
                document.add(table);
            } else {
                document.add(new Paragraph("No se encontraron miembros activos y mayores de edad con los filtros aplicados.", fontSmallInfo));
            }

            document.close();
            JOptionPane.showMessageDialog(null, "PDF generado exitosamente:\n" + filePath, "PDF Generado", JOptionPane.INFORMATION_MESSAGE);

            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(new File(filePath));
            }

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "Error al generar el PDF:\n" + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private PdfPTable createMemberTableHeader(float[] widths) throws DocumentException {
        PdfPTable table = new PdfPTable(4);
        table.setWidths(widths);
        table.setWidthPercentage(100f);
        table.setSpacingBefore(10f);
        table.setSpacingAfter(20f);

        addTableHeaderCell(table, "DUI", fontTablaHeader, new BaseColor(60, 60, 60));
        addTableHeaderCell(table, "Nombre Completo", fontTablaHeader, new BaseColor(60, 60, 60));
        addTableHeaderCell(table, "Conocido por", fontTablaHeader, new BaseColor(60, 60, 60));
        addTableHeaderCell(table, "Fecha de Nacimiento", fontTablaHeader, new BaseColor(60, 60, 60));

        return table;
    }

    private void addTableHeaderCell(PdfPTable table, String text, Font font, BaseColor bgColor) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(bgColor);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setPadding(5f);
        table.addCell(cell);
    }

    private void addTableRow(PdfPTable table, String dui, String nombre, String conocido, String fecha) {
        addTableCell(table, dui);
        addTableCell(table, nombre);
        addTableCell(table, conocido);
        addTableCell(table, fecha);
    }

    private void addTableCell(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "", fontTablaNormal));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setPadding(4f);
        table.addCell(cell);
    }

    private void addInfoCellNoBorder(PdfPTable table, String label, String value, Font labelFont, Font valueFont, int valueColspan) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        labelCell.setBorder(PdfPCell.NO_BORDER);
        labelCell.setPadding(5);
        table.addCell(labelCell);

        PdfPCell valueCell = new PdfPCell(new Phrase(value, valueFont));
        valueCell.setBorder(PdfPCell.NO_BORDER);
        valueCell.setColspan(valueColspan);
        valueCell.setPadding(5);
        table.addCell(valueCell);
    }

    private String valorSeguro(String s) {
        return (s != null && !s.isBlank()) ? s : "No hay dato";
    }

    private String valorSeguroFecha(java.sql.Date d) {
        if (d == null) {
            return "No hay dato";
        }
        return new SimpleDateFormat("dd/MMM/yyyy").format(d);
    }

    private String limpiarNombre(String texto) {
        return texto.replaceAll("(?i)\\b(hna?\\.?)+\\b", "").trim();
    }

    private String limpiarNombreArchivo(String nombre) {
        if (nombre == null) {
            return "";
        }
        return nombre.replaceAll("[^a-zA-Z0-9 \\-_]", "").trim();
    }
}
