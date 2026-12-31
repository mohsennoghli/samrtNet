import QrScanner from '@/shared/components/QrScanner.tsx';
import type { Equipment } from '@/features/equipment/types.ts';

// صفحه اسکن QR/بارکد برچسب دستگاه با دوربین موبایل؛
// با پیدا شدن دستگاه، پرونده کاملش باز می‌شود. ورود دستی کد هم همین‌جاست.
interface ScanPageProps {
  onOpenEquipment: (id: number) => void;
}

export default function ScanPage({ onOpenEquipment }: ScanPageProps) {
  return (
    <div>
      <div className="page-head">
        <div>
          <h1 className="page-title">اسکن QR دستگاه</h1>
          <p className="page-subtitle">
            QR یا بارکد روی برچسب دستگاه را اسکن کنید تا پرونده‌اش باز شود.
          </p>
        </div>
      </div>
      <QrScanner onFound={(equipment: Equipment) => onOpenEquipment(equipment.id)} />
    </div>
  );
}
