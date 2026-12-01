-- Opcional, sobre una base existente. Hibernate (hbm2ddl update) crea las columnas solo, pero las
-- entidades ya cargadas quedan sin ubicación y no aparecen en los mapas. Esto completa las del seed.
-- Ejecutar después de haber iniciado una vez la nueva version.
SET NAMES utf8mb4;
UPDATE entidad_beneficiaria SET latitud = -34.4705, longitud = -59.4890
WHERE razon_social = 'Escuela Rural N°10' AND latitud IS NULL;
UPDATE entidad_beneficiaria SET latitud = -34.3467, longitud = -58.7920
WHERE razon_social = 'Comedor Escobar Sonrisas' AND latitud IS NULL;
UPDATE entidad_beneficiaria SET latitud = -34.9214, longitud = -57.9545
WHERE razon_social = 'Espacio de Tutorías Barrio Norte' AND latitud IS NULL;
UPDATE entidad_beneficiaria SET latitud = -34.6624, longitud = -58.3650
WHERE razon_social = 'Comedor Barrio Sur' AND latitud IS NULL;
UPDATE entidad_beneficiaria SET latitud = -34.5703, longitud = -59.1050
WHERE razon_social = 'Hogar San José' AND latitud IS NULL;
UPDATE entidad_beneficiaria SET latitud = -34.8069, longitud = -58.2760
WHERE razon_social = 'Merendero Los Pibes' AND latitud IS NULL;
UPDATE entidad_beneficiaria SET latitud = -27.3671, longitud = -55.8961
WHERE razon_social = 'Merendero Mitaí' AND latitud IS NULL;
UPDATE entidad_beneficiaria SET latitud = -41.1335, longitud = -71.3103
WHERE razon_social = 'Hogar Escuela Bariloche' AND latitud IS NULL;
UPDATE entidad_beneficiaria SET latitud = -24.7883, longitud = -65.4106
WHERE razon_social = 'Comedor Los Changuitos' AND latitud IS NULL;
