import { useEffect, useRef } from 'react';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import type { Position } from '../location';

interface Props {
  initial: Position | null;
  picked: Position | null;
  onPick: (p: Position) => void;
}

/** Centre par défaut : Tunis (démo). Fonds de carte OpenStreetMap, avec la mention obligatoire de l'attribution. */
const TUNIS: [number, number] = [36.8065, 10.1815];

/** Carte Leaflet : on touche la carte ou on déplace le repère pour choisir le point. */
export default function MapPickerMap({ initial, picked, onPick }: Props) {
  const host = useRef<HTMLDivElement>(null);
  const marker = useRef<L.Marker | null>(null);
  const map = useRef<L.Map | null>(null);
  const onPickRef = useRef(onPick);
  onPickRef.current = onPick;

  useEffect(() => {
    if (!host.current) return;
    const start: [number, number] = initial ? [initial.latitude, initial.longitude] : TUNIS;
    const m = L.map(host.current, { center: start, zoom: initial ? 17 : 13, keyboard: true });
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '© <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener noreferrer">OpenStreetMap</a> contributors',
    }).addTo(m);
    const icon = L.divIcon({ className: 'mappick__pin', html: '<span aria-hidden="true"></span>', iconSize: [30, 42], iconAnchor: [15, 42] });
    const put = (lat: number, lng: number) => {
      if (marker.current) marker.current.setLatLng([lat, lng]);
      else {
        marker.current = L.marker([lat, lng], { icon, draggable: true, keyboard: true, title: 'Repère de livraison : déplace-le' }).addTo(m);
        marker.current.on('dragend', () => {
          const ll = marker.current!.getLatLng();
          onPickRef.current({ latitude: ll.lat, longitude: ll.lng });
        });
      }
    };
    if (initial) put(initial.latitude, initial.longitude);
    m.on('click', (e: L.LeafletMouseEvent) => {
      put(e.latlng.lat, e.latlng.lng);
      onPickRef.current({ latitude: e.latlng.lat, longitude: e.latlng.lng });
    });
    map.current = m;
    return () => {
      m.remove();
      map.current = null;
      marker.current = null;
    };
    // La carte est créée une fois ; le repère suit ensuite les clics et les glissements.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    if (picked && marker.current) marker.current.setLatLng([picked.latitude, picked.longitude]);
  }, [picked]);

  return <div ref={host} className="mappick__map" role="application" aria-label="Carte : touche un point ou déplace le repère pour choisir où livrer" />;
}
