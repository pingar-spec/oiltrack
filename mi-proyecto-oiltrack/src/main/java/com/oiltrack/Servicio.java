package com.oiltrack;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "servicios")
public class Servicio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "vehiculo_id", nullable = false)
    private Vehiculo vehiculo;

    @Column(nullable = true)
    private String rubro; // ACEITE, LLANTAS, PRODUCTOS

    @Column(nullable = true)
    private String tipoAceite;

    @Column(nullable = true)
    private Integer kilometraje;

    @Column(nullable = true)
    private Integer proximoCambioKm;

    @Column(nullable = true, precision = 10, scale = 2)
    private BigDecimal precio;

    @Column(nullable = true, precision = 10, scale = 2)
    private BigDecimal creditoGenerado;

    @Column(nullable = true, length = 7)
    private String mesCiclo; // Ej: 2026-12

    private LocalDate fechaServicio;

    @Column(columnDefinition = "TEXT")
    private String observaciones;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Vehiculo getVehiculo() { return vehiculo; }
    public void setVehiculo(Vehiculo vehiculo) { this.vehiculo = vehiculo; }

    public String getRubro() { return rubro; }
    public void setRubro(String rubro) { this.rubro = rubro; }

    public String getTipoAceite() { return tipoAceite; }
    public void setTipoAceite(String tipoAceite) { this.tipoAceite = tipoAceite; }

    public Integer getKilometraje() { return kilometraje; }
    public void setKilometraje(Integer kilometraje) { this.kilometraje = kilometraje; }

    public Integer getProximoCambioKm() { return proximoCambioKm; }
    public void setProximoCambioKm(Integer proximoCambioKm) { this.proximoCambioKm = proximoCambioKm; }

    public BigDecimal getPrecio() { return precio; }
    public void setPrecio(BigDecimal precio) { this.precio = precio; }

    public BigDecimal getCreditoGenerado() { return creditoGenerado; }
    public void setCreditoGenerado(BigDecimal creditoGenerado) { this.creditoGenerado = creditoGenerado; }

    public String getMesCiclo() { return mesCiclo; }
    public void setMesCiclo(String mesCiclo) { this.mesCiclo = mesCiclo; }

    public LocalDate getFechaServicio() { return fechaServicio; }
    public void setFechaServicio(LocalDate fechaServicio) { this.fechaServicio = fechaServicio; }

    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
}
