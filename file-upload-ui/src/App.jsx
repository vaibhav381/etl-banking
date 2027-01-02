import {useState} from 'react'
import {useEffect} from 'react'
import FileAuditGrid from "./FileAuditGrid.jsx";
import Popup from "./Popup.jsx";

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || ''
export default function App() {
    const [file, setFile] = useState(null)
    const [period, setPeriod] = useState('202612')
    const [type, setType] = useState('BSST')
    const [message, setMessage] = useState('')
    const [busy, setBusy] = useState(false)
    const [isValidationEnabled, setIsValidationEnabled] = useState(false)
    const [files, setFiles] = useState([])
    const [showGrid, setShowGrid] = useState(false);
    useEffect(() => {
        console.log("is Validated Enabled ", isValidationEnabled)
    }, [isValidationEnabled])

    async function submit(e) {
        e.preventDefault()
        if (!file) {
            setMessage('Please select a CSV file.');
            return
        }
        const body = new FormData()
        body.append('file', file);
        body.append('reportingPeriod', period);
        body.append('submissionType', type)
        setBusy(true);
        setMessage('')
        try {
            const response = await fetch(`${API_BASE_URL}/api/slam/files`, {method: 'POST', body})
            const result = await response.json()
            if (!response.ok) throw new Error(result.error || 'Upload failed')
            setMessage(`Upload successful. File ID: ${result.fileId}`)
        } catch (err) {
            setMessage(`Error: ${err.message}`)
        } finally {
            setBusy(false)
        }
    }

    async function getAllFiles() {
        try {
            const response = await fetch(`${API_BASE_URL}/api/files/data`)
            const result = await response.json()
            setFiles(result)
            setShowGrid(true);
            console.log(files)
        } catch (err) {
        }
    }


    return <main className="card">
        <h1>Banking File Platform</h1><p>Upload a reporting CSV file for processing.</p>

        {showGrid && (<Popup title="Uploaded Files" onClose={() => setShowGrid(false)}
                             children={<FileAuditGrid files={files}/>}/>)}

        <form onSubmit={submit}>
            <label>Reporting period (YYYYMM)
                <input value={period} onChange={e => setPeriod(e.target.value)} pattern="\d{6}" required/>
            </label>
            <label>Submission type
                <select value={type} onChange={e => setType(e.target.value)}>
                    <option>BSST</option>
                    <option>CARDS</option>
                    <option>MORTGAGE</option>
                </select>
            </label>
            <label> Enable Validation before Upload
                <input type="checkbox" checked={isValidationEnabled} onChange={e => {
                    setIsValidationEnabled(e.target.checked);
                }}/>
            </label>
            <p>{isValidationEnabled ? "Validation Enabled" : "Validation Disabled"}</p>
            <label>CSV file
                <input type="file" accept=".csv,text/csv" onChange={e => setFile(e.target.files[0])} required/>
            </label>

            <button disabled={busy}>{busy ? 'Uploading...' : 'Upload file'}</button>
            <button type="button" onClick={() => getAllFiles()}>Search All</button>
        </form>
        {message && <p className="message">{message}</p>}


    </main>
}
