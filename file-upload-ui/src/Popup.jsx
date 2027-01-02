import FileAuditGrid from "./FileAuditGrid.jsx";

export default function Popup({title,onClose,children}){
    return (
        <div className="popup-overlay">
            <div className="popup-content">
                <h2>{title}</h2>
                {children}
                <button type="button" onClick={onClose}>
                    Close
                </button>
            </div>
        </div>
    )
}