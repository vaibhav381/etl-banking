export default function FileAuditGrid({files}) {
    return (
        <div>
            <h2>File Details</h2>
            <table>
                <thead>
                <tr>
                    <th>File Name</th>
                    <th>Reporting Period</th>
                    <th>Submission Type</th>
                    <th>Status</th>
                    <th>Created At</th>
                </tr>
                </thead>
                <tbody>
                {
                    files.map(file=>(
                        <tr key={file.id}>
                            <td>{file.fileName}</td>
                            <td>{file.reportingPeriod}</td>
                            <td>{file.submissionType}</td>
                            <td>{file.status}</td>
                            <td>{file.createdAt}</td>
                        </tr>
                    ))
                }
                </tbody>
            </table>
        </div>

    )
}