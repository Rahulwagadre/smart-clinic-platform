import type { PrescriptionItem } from "../../app/types";

function MedicineList({ items }: { items: PrescriptionItem[] }) {
  return (
    <ol className="list-decimal space-y-1 pl-6">
      {items.map((item, index) => (
        <li key={index}>
          <strong>{item.medicine}</strong>
          {[item.dose, item.frequency, item.days && `${item.days} ${item.days === 1 ? "day" : "days"}`, item.instructions]
            .filter(Boolean)
            .map((detail) => `, ${detail}`)}
        </li>
      ))}
    </ol>
  );
}

export default MedicineList;
